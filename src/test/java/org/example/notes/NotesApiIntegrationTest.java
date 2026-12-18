package org.example.notes;

import org.example.notes.model.NoteSummary;
import org.example.notes.persistence.NoteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end API scenarios on the real wiring (Tomcat on a random port, Spring MVC, service, JDBC, in-memory H2, JDK
 * HttpClient). Covers REQ-001..REQ-028 (API side), REQ-031, REQ-033. Every scenario asserts the stored data by reading
 * it back through the API, not only the status codes. Titles are unique per scenario where order matters.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NotesApiIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private NoteRepository repository;

    @Autowired
    private ObjectMapper json;

    private final HttpClient client = HttpClient.newHttpClient();
    private final AtomicInteger keyCounter = new AtomicInteger();

    @BeforeEach
    void emptyDatabase() {
        for (NoteSummary note : repository.findAllSummaries()) {
            repository.delete(note.id());
        }
    }

    // ---- helpers -------------------------------------------------------------------------------------------

    private HttpResponse<String> send(String method, String path, String key, String body) throws IOException,
            InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (key != null) {
            builder.header("Idempotency-Key", key);
        }
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> call(String method, String path, String body) throws IOException,
            InterruptedException {
        return send(method, path, null, body);
    }

    private HttpResponse<String> createWithKey(String key, String body) throws IOException, InterruptedException {
        return send("POST", "/api/notes", key, body);
    }

    private String freshKey() {
        return "api-test-key-" + keyCounter.incrementAndGet();
    }

    private String body(String title, String description) throws IOException {
        return json.writeValueAsString(Map.of("title", title, "description", description));
    }

    private JsonNode tree(HttpResponse<String> response) throws IOException {
        return json.readTree(response.body());
    }

    private long create(String title, String description) throws Exception {
        HttpResponse<String> response = createWithKey(freshKey(), body(title, description));
        assertThat(response.statusCode()).isEqualTo(201);
        return tree(response).get("id").asLong();
    }

    private List<String> listedTitles() throws Exception {
        HttpResponse<String> response = call("GET", "/api/notes", null);
        assertThat(response.statusCode()).isEqualTo(200);
        List<String> titles = new ArrayList<>();
        tree(response).forEach(n -> titles.add(n.get("title").asString()));
        return titles;
    }

    private void assertApiError(HttpResponse<String> response, int status, String field) throws IOException {
        assertThat(response.statusCode()).isEqualTo(status);
        JsonNode error = tree(response);
        assertThat(error.get("status").asInt()).isEqualTo(status);
        assertThat(error.get("message").asString()).isNotBlank();
        if (field != null) {
            List<String> fields = new ArrayList<>();
            error.get("fieldErrors").forEach(f -> fields.add(f.get("field").asString()));
            assertThat(fields).contains(field);
        }
    }

    // ---- scenarios -----------------------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-009: an empty list is an empty array")
    void emptyListIsAnEmptyArray() throws Exception {
        HttpResponse<String> response = call("GET", "/api/notes", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("[]");
    }

    @Test
    @DisplayName("REQ-001 REQ-004 REQ-008 REQ-014 REQ-020: full create, list, view, update, delete scenario")
    void fullCreateListViewUpdateDeleteScenario() throws Exception {
        HttpResponse<String> created = createWithKey(freshKey(), body("First", "one"));
        assertThat(created.statusCode()).isEqualTo(201);
        long firstId = tree(created).get("id").asLong();
        assertThat(created.headers().firstValue("Location")).contains("/api/notes/" + firstId);
        assertThat(tree(created).get("title").asString()).isEqualTo("First");
        assertThat(tree(created).get("description").asString()).isEqualTo("one");

        long secondId = create("Second", "two");
        assertThat(listedTitles()).containsExactly("Second", "First");

        HttpResponse<String> viewed = call("GET", "/api/notes/" + firstId, null);
        assertThat(viewed.statusCode()).isEqualTo(200);
        assertThat(tree(viewed).get("title").asString()).isEqualTo("First");
        assertThat(tree(viewed).get("description").asString()).isEqualTo("one");

        HttpResponse<String> updated = call("PUT", "/api/notes/" + firstId, body("First edited", "uno"));
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(tree(updated).get("title").asString()).isEqualTo("First edited");
        assertThat(listedTitles()).containsExactly("Second", "First edited");
        assertThat(tree(call("GET", "/api/notes/" + firstId, null)).get("description").asString()).isEqualTo("uno");

        HttpResponse<String> deleted = call("DELETE", "/api/notes/" + secondId, null);
        assertThat(deleted.statusCode()).isEqualTo(204);
        assertThat(deleted.body()).isEmpty();
        assertThat(listedTitles()).containsExactly("First edited");
        assertThat(call("GET", "/api/notes/" + secondId, null).statusCode()).isEqualTo(404);
    }

    @Test
    @DisplayName("REQ-007 REQ-008: the list has exactly id and title, the detail exactly id, title and description")
    void listAndDetailJsonHaveTheDesignedFields() throws Exception {
        long id = create("t", "d");

        JsonNode single = tree(call("GET", "/api/notes/" + id, null));
        JsonNode listed = tree(call("GET", "/api/notes", null)).get(0);

        assertThat(propertyNames(single)).containsExactlyInAnyOrder("id", "title", "description");
        assertThat(propertyNames(listed)).containsExactlyInAnyOrder("id", "title");
    }

    private static List<String> propertyNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.propertyNames().forEach(names::add);
        return names;
    }

    @Test
    @DisplayName("Q-004: a title of 100 and a description of 1000 characters are accepted exactly")
    void titleOf100AndDescriptionOf1000AreAcceptedExactly() throws Exception {
        String title = "t".repeat(100);
        String description = "d".repeat(1000);

        long id = create(title, description);

        JsonNode stored = tree(call("GET", "/api/notes/" + id, null));
        assertThat(stored.get("title").asString()).isEqualTo(title);
        assertThat(stored.get("description").asString()).isEqualTo(description);
    }

    @Test
    @DisplayName("Q-011: values are stored and returned untrimmed")
    void valuesAreStoredAndReturnedUntrimmed() throws Exception {
        long id = create("  spaced  ", " text ");

        JsonNode stored = tree(call("GET", "/api/notes/" + id, null));
        assertThat(stored.get("title").asString()).isEqualTo("  spaced  ");
        assertThat(stored.get("description").asString()).isEqualTo(" text ");
    }

    @Test
    @DisplayName("REQ-033: quotes and SQL fragments are stored literally and the table survives")
    void sqlFragmentsAreStoredLiterally() throws Exception {
        String title = "x'); DROP TABLE note; --";

        long id = create(title, "\"quoted\" 'single' ; DELETE FROM note");

        assertThat(tree(call("GET", "/api/notes/" + id, null)).get("title").asString()).isEqualTo(title);
        assertThat(listedTitles()).containsExactly(title);
    }

    @Test
    @DisplayName("REQ-024 REQ-025 REQ-026 REQ-027: an invalid create names the field and stores nothing")
    void invalidCreateIsRejectedWithTheFieldNamedAndNothingStored() throws Exception {
        record Case(String body, String field) { }
        List<Case> cases = List.of(
                new Case("{\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"t\"}", "description"),
                new Case("{\"title\":null,\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"\",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"   \",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"\\u00a0\",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"\\u200b\",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"t\",\"description\":\" \\t\\n \"}", "description"),
                new Case("{\"title\":\"" + "t".repeat(101) + "\",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"t\",\"description\":\"" + "d".repeat(1001) + "\"}", "description"));

        for (Case c : cases) {
            assertApiError(createWithKey(freshKey(), c.body()), 400, c.field());
        }
        assertThat(listedTitles()).isEmpty();
    }

    @Test
    @DisplayName("REQ-027 BR-004: an invalid update is rejected and leaves the stored note identical")
    void invalidUpdateIsRejectedAndLeavesTheStoredNoteIdentical() throws Exception {
        long id = create("keep", "me");
        String before = call("GET", "/api/notes/" + id, null).body();

        assertApiError(call("PUT", "/api/notes/" + id, "{\"title\":\"\",\"description\":\"x\"}"), 400, "title");
        assertApiError(call("PUT", "/api/notes/" + id, body("t", "d".repeat(1001))), 400, "description");

        assertThat(call("GET", "/api/notes/" + id, null).body()).isEqualTo(before);
    }

    @Test
    @DisplayName("REQ-017 REQ-023: get, update and delete of a missing note return 404 and change nothing")
    void getUpdateAndDeleteOfMissingNoteReturn404() throws Exception {
        long existing = create("stays", "same");
        String before = call("GET", "/api/notes", null).body();

        assertApiError(call("GET", "/api/notes/424242", null), 404, null);
        assertApiError(call("PUT", "/api/notes/424242", body("t", "d")), 404, null);
        assertApiError(call("DELETE", "/api/notes/424242", null), 404, null);
        assertThat(tree(call("GET", "/api/notes/424242", null)).get("message").asString())
                .isEqualTo("Note 424242 not found");

        assertThat(call("GET", "/api/notes", null).body()).isEqualTo(before);
        assertThat(tree(call("GET", "/api/notes/" + existing, null)).get("title").asString()).isEqualTo("stays");
    }

    @Test
    @DisplayName("REQ-027: an invalid body for a missing note returns 400 before the existence check")
    void invalidBodyForMissingNoteReturns400BeforeNotFound() throws Exception {
        assertApiError(call("PUT", "/api/notes/424242", "{\"title\":\"\",\"description\":\"d\"}"), 400, "title");
    }

    @Test
    @DisplayName("REQ-031: non-numeric and huge ids return 400, zero and negative return 404")
    void nonNumericAndHugeIdsReturn400AndZeroOrNegativeReturn404() throws Exception {
        assertApiError(call("GET", "/api/notes/abc", null), 400, null);
        assertApiError(call("GET", "/api/notes/99999999999999999999", null), 400, null);
        assertApiError(call("GET", "/api/notes/0", null), 404, null);
        assertApiError(call("GET", "/api/notes/-3", null), 404, null);
    }

    @Test
    @DisplayName("REQ-031: the server keeps serving valid requests after each kind of error")
    void serverKeepsServingValidRequestsAfterEachKindOfError() throws Exception {
        assertThat(call("POST", "/api/notes", "{bad").statusCode()).isEqualTo(400);
        assertThat(createWithKey(freshKey(), "{\"title\":[],\"description\":\"d\"}").statusCode()).isEqualTo(400);
        assertThat(call("GET", "/api/notes/abc", null).statusCode()).isEqualTo(400);
        assertThat(call("GET", "/api/notes/9999", null).statusCode()).isEqualTo(404);
        assertThat(call("GET", "/api/unknown", null).statusCode()).isEqualTo(404);
        assertThat(call("PATCH", "/api/notes", "{}").statusCode()).isEqualTo(405);
        HttpResponse<String> textPlain = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/notes"))
                        .header("Content-Type", "text/plain").header("Idempotency-Key", freshKey())
                        .POST(HttpRequest.BodyPublishers.ofString("hello")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(textPlain.statusCode()).isEqualTo(415);

        assertThat(create("still", "works")).isPositive();
        assertThat(listedTitles()).containsExactly("still");
    }

    @Test
    @DisplayName("REQ-031 REQ-033: blank or oversize input never reaches the database and never gives 500")
    void blankOrOversizeInputNeverReachesTheDatabaseAndNeverGives500() throws Exception {
        List<String> bodies = List.of(
                "{\"title\":\"   \",\"description\":\"d\"}",
                "{\"title\":\"" + "x".repeat(5000) + "\",\"description\":\"d\"}",
                "{\"title\":\"t\",\"description\":\"" + "y".repeat(100000) + "\"}");

        for (String bad : bodies) {
            assertThat(createWithKey(freshKey(), bad).statusCode()).isEqualTo(400);
        }
        assertThat(listedTitles()).isEmpty();
    }

    @Test
    @DisplayName("REQ-033: a note changes only through an explicit valid PUT or DELETE")
    void aNoteChangesOnlyThroughExplicitPutOrDelete() throws Exception {
        long id = create("stable", "text");
        String snapshot = call("GET", "/api/notes", null).body();
        String detail = call("GET", "/api/notes/" + id, null).body();

        call("GET", "/api/notes/" + id, null);
        call("GET", "/api/notes", null);
        createWithKey(freshKey(), "{\"title\":\"\",\"description\":\"d\"}");
        call("PUT", "/api/notes/" + id, "{\"title\":\"x\"}");
        call("PUT", "/api/notes/" + (id + 1000), body("t", "d"));
        call("DELETE", "/api/notes/" + (id + 1000), null);

        assertThat(call("GET", "/api/notes", null).body()).isEqualTo(snapshot);
        assertThat(call("GET", "/api/notes/" + id, null).body()).isEqualTo(detail);
    }

    @Test
    @DisplayName("REQ-001 REQ-029: the static page and assets are served with security headers")
    void staticPageAndAssetsAreServedWithSecurityHeaders() throws Exception {
        for (String path : List.of("/", "/app.js", "/style.css")) {
            HttpResponse<String> response = call("GET", path, null);

            assertThat(response.statusCode()).as(path).isEqualTo(200);
            assertThat(response.headers().firstValue("Content-Security-Policy")).as(path)
                    .contains("default-src 'self'; frame-ancestors 'none'");
            assertThat(response.headers().firstValue("X-Content-Type-Options")).as(path).contains("nosniff");
        }
        assertThat(call("GET", "/", null).body()).contains("<title>Notes</title>");
    }

    @Test
    @DisplayName("D-8: a JSON number for a text field is accepted as text by the default mapper (behaviour note)")
    void jsonNumberForATextFieldIsCoercedToText() throws Exception {
        HttpResponse<String> response = createWithKey(freshKey(), "{\"title\":123,\"description\":\"d\"}");

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(tree(response).get("title").asString()).isEqualTo("123");
        assertThat(listedTitles()).containsExactly("123");
    }

    // ---- REQ-005, REQ-028: Idempotency-Key end to end --------------------------------------------------------

    @Test
    @DisplayName("D-4 REQ-005 REQ-027: a missing key with a valid body returns 400 and the count is unchanged")
    void missingKeyWithValidBodyReturns400AndStoresNothing() throws Exception {
        create("existing", "text");

        HttpResponse<String> response = call("POST", "/api/notes", body("New", "text"));

        assertApiError(response, 400, null);
        assertThat(tree(response).get("message").asString()).contains("Idempotency-Key");
        assertThat(tree(response).get("fieldErrors")).isEmpty();
        assertThat(listedTitles()).containsExactly("existing");
    }

    @Test
    @DisplayName("REQ-005: a retry with the same key returns 200 and the same note without a duplicate")
    void retryWithTheSameKeyReturns200AndTheSameNoteWithoutADuplicate() throws Exception {
        HttpResponse<String> first = createWithKey("retry-key-1", body("Once", "text"));
        HttpResponse<String> retry = createWithKey("retry-key-1", body("Once", "text"));

        assertThat(first.statusCode()).isEqualTo(201);
        assertThat(retry.statusCode()).isEqualTo(200);
        assertThat(tree(retry).get("id").asLong()).isEqualTo(tree(first).get("id").asLong());
        assertThat(retry.headers().firstValue("Location")).isEmpty();
        assertThat(listedTitles()).containsExactly("Once");
    }

    @Test
    @DisplayName("REQ-005: a concurrent double submit with the same key stores one note")
    void concurrentDoubleSubmitWithTheSameKeyStoresOneNote() throws Exception {
        String key = "double-submit-key";
        String payload = body("Double", "click");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<HttpResponse<String>>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("start latch timed out");
                    }
                    return createWithKey(key, payload);
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).as("both workers ready").isTrue();
            start.countDown();

            List<HttpResponse<String>> responses = new ArrayList<>();
            for (Future<HttpResponse<String>> future : futures) {
                responses.add(future.get(10, TimeUnit.SECONDS));
            }

            assertThat(responses).extracting(HttpResponse::statusCode).containsOnly(200, 201);
            assertThat(responses).filteredOn(r -> r.statusCode() == 201).hasSize(1);
            assertThat(tree(responses.get(0)).get("id").asLong()).isEqualTo(tree(responses.get(1)).get("id").asLong());
            assertThat(listedTitles()).containsExactly("Double");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("REQ-005 Q-003: deliberate identical content with different keys creates two notes")
    void sameContentWithDifferentKeysCreatesTwoNotes() throws Exception {
        assertThat(createWithKey("key-a", body("Twin", "text")).statusCode()).isEqualTo(201);
        assertThat(createWithKey("key-b", body("Twin", "text")).statusCode()).isEqualTo(201);

        assertThat(listedTitles()).containsExactly("Twin", "Twin");
    }

    @Test
    @DisplayName("REQ-005: the same key with different content returns 409 and stores nothing new")
    void sameKeyWithDifferentContentReturns409AndStoresNothingNew() throws Exception {
        assertThat(createWithKey("conflict-key", body("Original", "text")).statusCode()).isEqualTo(201);

        HttpResponse<String> conflict = createWithKey("conflict-key", body("Original", "edited"));

        assertApiError(conflict, 409, null);
        assertThat(tree(conflict).get("message").asString()).contains("earlier attempt may already have been saved");
        assertThat(listedTitles()).containsExactly("Original");
    }

    @Test
    @DisplayName("REQ-028 REQ-005: 409 recovery - K+A creates, K+B conflicts, a new key with B creates, both are listed")
    void conflictRecoveryWithANewKeyStoresTheEditedNote() throws Exception {
        HttpResponse<String> first = createWithKey("recover-key", body("Draft A", "text A"));
        assertThat(first.statusCode()).isEqualTo(201);

        HttpResponse<String> conflict = createWithKey("recover-key", body("Draft B", "text B"));
        assertApiError(conflict, 409, null);
        assertThat(listedTitles()).containsExactly("Draft A");

        HttpResponse<String> recovered = createWithKey("recover-key-2", body("Draft B", "text B"));
        assertThat(recovered.statusCode()).isEqualTo(201);

        assertThat(listedTitles()).containsExactly("Draft B", "Draft A");
        assertThat(tree(call("GET", "/api/notes/" + tree(recovered).get("id").asLong(), null))
                .get("description").asString()).isEqualTo("text B");
    }

    @Test
    @DisplayName("REQ-005 REQ-027: malformed keys return 400 and store nothing")
    void malformedKeysReturn400AndStoreNothing() throws Exception {
        for (String bad : List.of("a".repeat(65), "bad key", "semi;colon", "a/b")) {
            assertApiError(createWithKey(bad, body("t", "d")), 400, null);
        }
        assertThat(listedTitles()).isEmpty();
    }

    @Test
    @DisplayName("REQ-027 REQ-028: an invalid body with a key does not consume the key; the corrected body succeeds")
    void invalidBodyWithAKeyDoesNotConsumeTheKey() throws Exception {
        assertApiError(createWithKey("reusable-key", "{\"title\":\"\",\"description\":\"d\"}"), 400, "title");

        HttpResponse<String> valid = createWithKey("reusable-key", body("Fine", "d"));

        assertThat(valid.statusCode()).isEqualTo(201);
        assertThat(listedTitles()).containsExactly("Fine");
    }

    @Test
    @DisplayName("REQ-020 REQ-005: deleting the note releases its key")
    void deletingTheNoteReleasesItsKey() throws Exception {
        HttpResponse<String> first = createWithKey("release-key", body("Gone", "text"));
        assertThat(call("DELETE", "/api/notes/" + tree(first).get("id").asLong(), null).statusCode())
                .isEqualTo(204);

        HttpResponse<String> again = createWithKey("release-key", body("Gone", "text"));

        assertThat(again.statusCode()).isEqualTo(201);
        assertThat(listedTitles()).containsExactly("Gone");
    }

    @Test
    @DisplayName("CON-001 SEC: API responses are not cached")
    void apiResponsesAreNotCached() throws Exception {
        assertThat(call("GET", "/api/notes", null).headers().firstValue("Cache-Control")).contains("no-store");
    }
}
