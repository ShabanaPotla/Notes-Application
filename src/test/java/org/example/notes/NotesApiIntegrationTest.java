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

    /** Full ApiError contract (REQ-004.x): status, error, message, fieldErrors, JSON content type, no leaks. */
    private JsonNode assertApiErrorShape(HttpResponse<String> response, int status, String message, String label)
            throws IOException {
        assertThat(response.statusCode()).as(label).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).as(label)
                .startsWith("application/json");
        JsonNode error = tree(response);
        assertThat(error.get("status").asInt()).as(label).isEqualTo(status);
        assertThat(error.get("error").asString()).as(label).isNotBlank();
        assertThat(error.get("message").asString()).as(label).isNotBlank();
        assertThat(error.has("fieldErrors")).as(label).isTrue();
        assertThat(error.get("fieldErrors").isArray()).as(label).isTrue();
        if (message != null) {
            assertThat(error.get("message").asString()).as(label).isEqualTo(message);
        }
        assertThat(response.body()).as(label).doesNotContain("Exception").doesNotContain("\tat ")
                .doesNotContain("org.springframework").doesNotContain("java.lang");
        return error;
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
    void responseJsonHasExactlyIdTitleDescriptionAndTimestamps() throws Exception {
        long id = create("t", "d");

        JsonNode single = tree(call("GET", "/api/notes/" + id, null));
        JsonNode listed = tree(call("GET", "/api/notes", null)).get(0);

        for (JsonNode note : List.of(single, listed)) {
            List<String> names = new ArrayList<>();
            note.propertyNames().forEach(names::add);
            assertThat(names).containsExactlyInAnyOrder("id", "title", "description", "createdAt", "updatedAt");
        }
    }

    // ---- REQ-002 timestamps, REQ-003 search and paging -------------------------------------------------------

    @Test
    void createdNoteHasTimestampsAndUpdateKeepsCreatedAt() throws Exception {
        long id = create("t", "d");
        JsonNode before = tree(call("GET", "/api/notes/" + id, null));
        assertThat(before.get("createdAt").asString()).isNotBlank();
        assertThat(before.get("updatedAt").asString()).isEqualTo(before.get("createdAt").asString());

        Thread.sleep(20);
        HttpResponse<String> put = call("PUT", "/api/notes/" + id, body("t2", "d2"));
        assertThat(put.statusCode()).isEqualTo(200);
        JsonNode after = tree(put);

        assertThat(after.get("createdAt").asString()).isEqualTo(before.get("createdAt").asString());
        assertThat(java.time.Instant.parse(after.get("updatedAt").asString()))
                .isAfter(java.time.Instant.parse(before.get("updatedAt").asString()));
    }

    @Test
    void clientSuppliedTimestampsCannotBeSet() throws Exception {
        String payload = "{" + q("title") + ":" + q("t") + "," + q("description") + ":" + q("d") + ","
                + q("createdAt") + ":" + q("2000-01-01T00:00:00Z") + "}";
        HttpResponse<String> response = call("POST", "/api/notes", payload);
        if (response.statusCode() == 201) {
            assertThat(tree(response).get("createdAt").asString()).doesNotStartWith("2000-");
        } else {
            assertThat(response.statusCode()).isEqualTo(400);
        }
    }

    private static String q(String text) {
        return "\"" + text + "\"";
    }

    @Test
    void searchFiltersAndReportsTotalHeader() throws Exception {
        create("Groceries", "milk");
        create("Work", "Send REPORT");
        create("Other", "nothing");

        HttpResponse<String> response = call("GET", "/api/notes?q=report", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("X-Total-Count")).contains("1");
        assertThat(tree(response).get(0).get("title").asString()).isEqualTo("Work");
    }

    @Test
    void pagingReturnsSlicesNewestFirstWithFullTotal() throws Exception {
        for (int i = 1; i <= 5; i++) {
            create("note" + i, "text");
        }

        HttpResponse<String> page2 = call("GET", "/api/notes?limit=2&offset=2", null);

        assertThat(page2.headers().firstValue("X-Total-Count")).contains("5");
        List<String> titles = new ArrayList<>();
        tree(page2).forEach(n -> titles.add(n.get("title").asString()));
        assertThat(titles).containsExactly("note3", "note2");
    }

    @Test
    void offsetBeyondTotalIsOkAndEmpty() throws Exception {
        create("a", "b");

        HttpResponse<String> response = call("GET", "/api/notes?limit=10&offset=100", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(tree(response).size()).isZero();
        assertThat(response.headers().firstValue("X-Total-Count")).contains("1");
    }

    @Test
    void listWithoutParametersStillReturnsAllNotes() throws Exception {
        for (int i = 1; i <= 12; i++) {
            create("n" + i, "d");
        }

        HttpResponse<String> response = call("GET", "/api/notes", null);

        assertThat(tree(response).size()).isEqualTo(12);
        assertThat(response.headers().firstValue("X-Total-Count")).contains("12");
    }

    @Test
    void invalidListParametersReturn400ApiError() throws Exception {
        for (String query : List.of("limit=0", "limit=101", "limit=abc", "offset=-1", "offset=x",
                "q=" + "x".repeat(101))) {
            assertApiError(call("GET", "/api/notes?" + query, null), 400, null);
        }
    }

    @Test
    void searchTreatsPercentLiterally() throws Exception {
        create("100% done", "x");
        create("1000 done", "x");

        HttpResponse<String> response = call("GET", "/api/notes?q=100%25", null);

        assertThat(tree(response).size()).isEqualTo(1);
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
    void nonNumericAndHugeIdsReturn400() throws Exception {
        assertApiError(call("GET", "/api/notes/abc", null), 400, null);
        assertApiError(call("GET", "/api/notes/99999999999999999999", null), 400, null);
    }

    @Test
    void zeroAndNegativeIdsReturn400() throws Exception {
        assertApiError(call("GET", "/api/notes/0", null), 400, null);
        assertApiError(call("GET", "/api/notes/-3", null), 400, null);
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

    @Test
    void apiResponsesAreNotCached() throws Exception {
        assertThat(call("GET", "/api/notes", null).headers().firstValue("Cache-Control")).contains("no-store");
    }

    // ---- KAN-12 / REQ-004: consistent error responses ------------------------------------------------------

    private static final String INVALID_ID = "Id must be a positive whole number";

    private static final List<String> BAD_IDS = List.of("abc", "99999999999999999999", "0", "00", "-0", "+0", "-3",
            "0x0", "-0x3", "0x10", "+5");

    private static final List<String> BAD_BODIES = List.of(
            "{\"title\":\"t\",\"descri",
            "this is not json",
            "{\"title\":123,\"description\":\"d\"}",
            "");

    // TASK-007 (REQ-004.1, REQ-004.2)
    @Test
    void invalidIdsOnGetPutAndDeleteReturn400ApiError() throws Exception {
        for (String id : BAD_IDS) {
            for (String method : List.of("GET", "PUT", "DELETE")) {
                String payload = method.equals("PUT") ? body("t", "d") : null;
                assertApiErrorShape(call(method, "/api/notes/" + id, payload), 400, INVALID_ID, method + " " + id);
            }
        }
    }

    // TASK-007 positive controls
    @Test
    void leadingZeroAndNormalIdsAreStillAccepted() throws Exception {
        long id = create("seven", "text");
        assertThat(call("GET", "/api/notes/" + id, null).statusCode()).isEqualTo(200);
        assertThat(call("GET", "/api/notes/00" + id, null).statusCode()).isEqualTo(200);
        assertThat(call("PUT", "/api/notes/0" + id, body("changed", "text")).statusCode()).isEqualTo(200);
        assertThat(call("DELETE", "/api/notes/" + id, null).statusCode()).isEqualTo(204);
    }

    // TASK-008 (REQ-004.3)
    @Test
    void missingPositiveIdReturns404ApiErrorOnGetPutAndDelete() throws Exception {
        for (String method : List.of("GET", "PUT", "DELETE")) {
            String payload = method.equals("PUT") ? body("t", "d") : null;
            assertApiErrorShape(call(method, "/api/notes/424242", payload), 404, "Note 424242 not found", method);
        }
    }

    // TASK-009 (REQ-004.4)
    @Test
    void malformedBodyOnPostReturns400AndStoresNothing() throws Exception {
        for (String bad : BAD_BODIES) {
            assertApiErrorShape(call("POST", "/api/notes", bad), 400, null, "POST " + bad);
        }
        assertThat(listedTitles()).isEmpty();
    }

    // TASK-009 (REQ-004.4)
    @Test
    void malformedBodyOnPutReturns400AndLeavesNoteUnchanged() throws Exception {
        long id = create("keep", "me");
        String before = call("GET", "/api/notes/" + id, null).body();

        for (String bad : BAD_BODIES) {
            assertApiErrorShape(call("PUT", "/api/notes/" + id, bad), 400, null, "PUT " + bad);
        }

        assertThat(call("GET", "/api/notes/" + id, null).body()).isEqualTo(before);
    }

    // TASK-010 (REQ-004.5)
    @Test
    void invalidIdWinsOverBadBodyAndBadBodyWinsOverMissingNote() throws Exception {
        for (String bad : BAD_BODIES) {
            assertApiErrorShape(call("PUT", "/api/notes/0", bad), 400, INVALID_ID, "PUT 0 " + bad);
            assertApiErrorShape(call("PUT", "/api/notes/abc", bad), 400, INVALID_ID, "PUT abc " + bad);
            JsonNode error = assertApiErrorShape(call("PUT", "/api/notes/424242", bad), 400, null,
                    "PUT 424242 " + bad);
            assertThat(error.get("message").asString()).isNotEqualTo(INVALID_ID).doesNotContain("not found");
        }
    }

    // TASK-011 (NF1, NF2)
    @Test
    void noErrorCaseGives500AndServerKeepsServing() throws Exception {
        for (String id : BAD_IDS) {
            assertThat(call("GET", "/api/notes/" + id, null).statusCode()).as(id).isEqualTo(400);
        }
        for (String bad : BAD_BODIES) {
            assertThat(call("POST", "/api/notes", bad).statusCode()).as(bad).isEqualTo(400);
        }
        assertThat(call("GET", "/api/notes/424242", null).statusCode()).isEqualTo(404);

        assertThat(create("after", "errors")).isPositive();
        assertThat(listedTitles()).containsExactly("after");
    }
}
