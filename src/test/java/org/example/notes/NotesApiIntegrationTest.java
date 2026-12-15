package org.example.notes;

import org.example.notes.model.Note;
import org.example.notes.persistence.NoteRepository;
import org.junit.jupiter.api.BeforeEach;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end API scenarios on the real wiring (Tomcat on a random port, Spring MVC, service, JDBC, in-memory H2).
 * REQ-001..006, REQ-010, REQ-012, BR-001..BR-004, BR-007, BR-008.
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

    @BeforeEach
    void emptyDatabase() {
        for (Note note : repository.findAll()) {
            repository.delete(note.id());
        }
    }

    // ---- helpers -------------------------------------------------------------------------------------------

    private HttpResponse<String> call(String method, String path, String body) throws IOException,
            InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String body(String title, String description) throws IOException {
        return json.writeValueAsString(Map.of("title", title, "description", description));
    }

    private JsonNode tree(HttpResponse<String> response) throws IOException {
        return json.readTree(response.body());
    }

    private long create(String title, String description) throws Exception {
        HttpResponse<String> response = call("POST", "/api/notes", body(title, description));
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
    void emptyListIsAnEmptyArray() throws Exception {
        HttpResponse<String> response = call("GET", "/api/notes", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("[]");
    }

    @Test
    void fullCreateListViewUpdateDeleteScenario() throws Exception {
        HttpResponse<String> created = call("POST", "/api/notes", body("First", "one"));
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

        HttpResponse<String> updated = call("PUT", "/api/notes/" + firstId, body("First edited", "uno"));
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(tree(updated).get("title").asString()).isEqualTo("First edited");
        assertThat(listedTitles()).containsExactly("Second", "First edited");

        HttpResponse<String> deleted = call("DELETE", "/api/notes/" + secondId, null);
        assertThat(deleted.statusCode()).isEqualTo(204);
        assertThat(deleted.body()).isEmpty();
        assertThat(listedTitles()).containsExactly("First edited");
        assertThat(call("GET", "/api/notes/" + secondId, null).statusCode()).isEqualTo(404);
    }

    @Test
    void responseJsonHasExactlyIdTitleAndDescription() throws Exception {
        long id = create("t", "d");

        JsonNode single = tree(call("GET", "/api/notes/" + id, null));
        JsonNode listed = tree(call("GET", "/api/notes", null)).get(0);

        for (JsonNode note : List.of(single, listed)) {
            List<String> names = new ArrayList<>();
            note.propertyNames().forEach(names::add);
            assertThat(names).containsExactlyInAnyOrder("id", "title", "description");
        }
    }

    @Test
    void titleOf100AndDescriptionOf1000AreAcceptedExactly() throws Exception {
        String title = "t".repeat(100);
        String description = "d".repeat(1000);

        long id = create(title, description);

        JsonNode stored = tree(call("GET", "/api/notes/" + id, null));
        assertThat(stored.get("title").asString()).isEqualTo(title);
        assertThat(stored.get("description").asString()).isEqualTo(description);
    }

    @Test
    void valuesAreStoredAndReturnedUntrimmed() throws Exception {
        long id = create("  spaced  ", " text ");

        JsonNode stored = tree(call("GET", "/api/notes/" + id, null));
        assertThat(stored.get("title").asString()).isEqualTo("  spaced  ");
        assertThat(stored.get("description").asString()).isEqualTo(" text ");
    }

    @Test
    void invalidCreateIsRejectedWithTheFieldNamedAndNothingStored() throws Exception {
        record Case(String body, String field) { }
        List<Case> cases = List.of(
                new Case("{\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"t\"}", "description"),
                new Case("{\"title\":null,\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"\",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"   \",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"\\u00a0\",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"t\",\"description\":\" \\t\\n \"}", "description"),
                new Case("{\"title\":\"" + "t".repeat(101) + "\",\"description\":\"d\"}", "title"),
                new Case("{\"title\":\"t\",\"description\":\"" + "d".repeat(1001) + "\"}", "description"));

        for (Case c : cases) {
            assertApiError(call("POST", "/api/notes", c.body()), 400, c.field());
        }
        assertThat(listedTitles()).isEmpty();
    }

    @Test
    void invalidUpdateIsRejectedAndLeavesTheStoredNoteIdentical() throws Exception {
        long id = create("keep", "me");
        String before = call("GET", "/api/notes/" + id, null).body();

        assertApiError(call("PUT", "/api/notes/" + id, "{\"title\":\"\",\"description\":\"x\"}"), 400, "title");
        assertApiError(call("PUT", "/api/notes/" + id, body("t", "d".repeat(1001))), 400, "description");

        assertThat(call("GET", "/api/notes/" + id, null).body()).isEqualTo(before);
    }

    @Test
    void getUpdateAndDeleteOfMissingNoteReturn404() throws Exception {
        assertApiError(call("GET", "/api/notes/424242", null), 404, null);
        assertApiError(call("PUT", "/api/notes/424242", body("t", "d")), 404, null);
        assertApiError(call("DELETE", "/api/notes/424242", null), 404, null);
        assertThat(tree(call("GET", "/api/notes/424242", null)).get("message").asString())
                .isEqualTo("Note 424242 not found");
    }

    @Test
    void invalidBodyForMissingNoteReturns400BeforeNotFound() throws Exception {
        assertApiError(call("PUT", "/api/notes/424242", "{\"title\":\"\",\"description\":\"d\"}"), 400, "title");
    }

    @Test
    void nonNumericAndHugeIdsReturn400AndZeroOrNegativeReturn404() throws Exception {
        assertApiError(call("GET", "/api/notes/abc", null), 400, null);
        assertApiError(call("GET", "/api/notes/99999999999999999999", null), 400, null);
        assertApiError(call("GET", "/api/notes/0", null), 404, null);
        assertApiError(call("GET", "/api/notes/-3", null), 404, null);
    }

    @Test
    void serverKeepsServingValidRequestsAfterEachKindOfError() throws Exception {
        assertThat(call("POST", "/api/notes", "{bad").statusCode()).isEqualTo(400);
        assertThat(call("POST", "/api/notes", "{\"title\":123,\"description\":\"d\"}").statusCode()).isEqualTo(400);
        assertThat(call("GET", "/api/notes/abc", null).statusCode()).isEqualTo(400);
        assertThat(call("GET", "/api/notes/9999", null).statusCode()).isEqualTo(404);
        assertThat(call("GET", "/api/unknown", null).statusCode()).isEqualTo(404);
        assertThat(call("PATCH", "/api/notes", "{}").statusCode()).isEqualTo(405);

        assertThat(create("still", "works")).isPositive();
        assertThat(listedTitles()).containsExactly("still");
    }

    @Test
    void blankOrOversizeInputNeverReachesTheDatabaseAndNeverGives500() throws Exception {
        List<String> bodies = List.of(
                "{\"title\":\"   \",\"description\":\"d\"}",
                "{\"title\":\"" + "x".repeat(5000) + "\",\"description\":\"d\"}",
                "{\"title\":\"t\",\"description\":\"" + "y".repeat(100000) + "\"}");

        for (String bad : bodies) {
            assertThat(call("POST", "/api/notes", bad).statusCode()).isEqualTo(400);
        }
    }

    @Test
    void aNoteChangesOnlyThroughExplicitPutOrDelete() throws Exception {
        long id = create("stable", "text");
        String snapshot = call("GET", "/api/notes", null).body();

        call("GET", "/api/notes/" + id, null);
        call("GET", "/api/notes", null);
        call("POST", "/api/notes", "{\"title\":\"\",\"description\":\"d\"}");
        call("PUT", "/api/notes/" + id, "{\"title\":\"x\"}");
        call("PUT", "/api/notes/" + (id + 1000), body("t", "d"));
        call("DELETE", "/api/notes/" + (id + 1000), null);

        assertThat(call("GET", "/api/notes", null).body()).isEqualTo(snapshot);
    }

    @Test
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

    // ---- REQ-005 (AD-02): Idempotency-Key end to end ---------------------------------------------------------

    private HttpResponse<String> createWithKey(String key, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/notes"))
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", key)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void createWithoutKeyStillReturns201EachTime() throws Exception {
        long first = create("same", "content");
        long second = create("same", "content");

        assertThat(first).isNotEqualTo(second);
        assertThat(listedTitles()).hasSize(2);
    }

    @Test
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
    void sameContentWithDifferentKeysCreatesTwoNotes() throws Exception {
        assertThat(createWithKey("key-a", body("Twin", "text")).statusCode()).isEqualTo(201);
        assertThat(createWithKey("key-b", body("Twin", "text")).statusCode()).isEqualTo(201);

        assertThat(listedTitles()).containsExactly("Twin", "Twin");
    }

    @Test
    void sameKeyWithDifferentContentReturns409AndStoresNothingNew() throws Exception {
        assertThat(createWithKey("conflict-key", body("Original", "text")).statusCode()).isEqualTo(201);

        HttpResponse<String> conflict = createWithKey("conflict-key", body("Original", "edited"));

        assertApiError(conflict, 409, null);
        assertThat(tree(conflict).get("message").asString()).contains("earlier attempt may already have been saved");
        assertThat(listedTitles()).containsExactly("Original");
    }

    @Test
    void malformedKeysReturn400AndStoreNothing() throws Exception {
        for (String bad : List.of("a".repeat(65), "bad key", "semi;colon", "a/b")) {
            assertApiError(createWithKey(bad, body("t", "d")), 400, null);
        }
        assertThat(listedTitles()).isEmpty();
    }

    @Test
    void invalidBodyWithAKeyDoesNotConsumeTheKey() throws Exception {
        assertApiError(createWithKey("reusable-key", "{\"title\":\"\",\"description\":\"d\"}"), 400, "title");

        HttpResponse<String> valid = createWithKey("reusable-key", body("Fine", "d"));

        assertThat(valid.statusCode()).isEqualTo(201);
        assertThat(listedTitles()).containsExactly("Fine");
    }

    @Test
    void deletingTheNoteReleasesItsKey() throws Exception {
        HttpResponse<String> first = createWithKey("release-key", body("Gone", "text"));
        assertThat(call("DELETE", "/api/notes/" + tree(first).get("id").asLong(), null).statusCode()).isEqualTo(204);

        HttpResponse<String> again = createWithKey("release-key", body("Gone", "text"));

        assertThat(again.statusCode()).isEqualTo(201);
        assertThat(listedTitles()).containsExactly("Gone");
    }

    @Test
    void apiResponsesAreNotCached() throws Exception {
        assertThat(call("GET", "/api/notes", null).headers().firstValue("Cache-Control")).contains("no-store");
    }
}
