package org.example.notes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NotesApiIntegrationTest {

    private static final String EMOJI = "😀";
    private static final Map<String, String> JSON = Map.of("Content-Type", "application/json");

    private TestApp app;
    private int keyCounter;

    @BeforeEach
    void setUp() throws IOException {
        app = new TestApp();
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    private String nextKey() {
        return "key-" + (++keyCounter);
    }

    private TestApp.Response createOk(String title, String description) throws IOException {
        TestApp.Response response = app.create(title, description, nextKey());
        assertEquals(201, response.status(), response.body());
        return response;
    }

    // ---- happy paths ----

    @Test
    void createListGetUpdateDeleteHappyPath() throws IOException {
        TestApp.Response created = createOk("First", "Hello");
        long id = created.id();
        assertEquals("/api/notes/" + id, created.header("Location"));
        assertTrue(created.body().contains("\"title\":\"First\""));
        assertTrue(created.body().contains("\"createdAt\":\"2026-11-25T10:00:00.000Z\""));

        TestApp.Response list = app.get("/api/notes");
        assertEquals(200, list.status());
        assertTrue(list.body().contains("\"title\":\"First\""));

        TestApp.Response got = app.get("/api/notes/" + id);
        assertEquals(200, got.status());
        assertEquals(created.body(), got.body());

        app.clock.advance(Duration.ofMinutes(1));
        TestApp.Response updated = app.update(id, "Changed", "New body");
        assertEquals(200, updated.status());
        assertTrue(updated.body().contains("\"title\":\"Changed\""));
        assertTrue(updated.body().contains("\"createdAt\":\"2026-11-25T10:00:00.000Z\""));
        assertTrue(updated.body().contains("\"updatedAt\":\"2026-11-25T10:01:00.000Z\""));
        assertEquals(updated.body(), app.get("/api/notes/" + id).body());

        TestApp.Response deleted = app.delete(id);
        assertEquals(204, deleted.status());
        assertEquals("", deleted.body());
        assertEquals(404, app.get("/api/notes/" + id).status());
        assertEquals("[]", app.get("/api/notes").body());
    }

    @Test
    void emptyListIsAnEmptyArray() throws IOException {
        TestApp.Response response = app.get("/api/notes");

        assertEquals(200, response.status());
        assertEquals("[]", response.body());
    }

    @Test
    void searchFiltersByTitleOrDescriptionCaseInsensitive() throws IOException {
        long a = createOk("Alpha", "first note").id();
        app.clock.advance(Duration.ofSeconds(1));
        long b = createOk("Beta", "Contains KEYWORD here").id();
        app.clock.advance(Duration.ofSeconds(1));
        long c = createOk("Gamma keyword", "third").id();

        TestApp.Response response = app.get("/api/notes?q=keyword");

        assertEquals(200, response.status(), response.body());
        String body = response.body();

        assertTrue(body.contains("\"id\":" + b), body);
        assertTrue(body.contains("\"id\":" + c), body);
        assertFalse(body.contains("\"id\":" + a), body);
        assertEquals(2, body.split("\"id\":", -1).length - 1, body);
    }

    @Test
    void missingOrBlankQBehavesLikeList() throws IOException {
        long a = createOk("one", "d").id();
        app.clock.advance(Duration.ofSeconds(1));
        long b = createOk("two", "d").id();

        String listBody = app.get("/api/notes").body();

        assertEquals(listBody, app.get("/api/notes?").body());
        assertEquals(listBody, app.get("/api/notes?q=").body());
        assertEquals(listBody, app.get("/api/notes?q=   ").body());
        assertTrue(listBody.contains("\"id\":" + a), listBody);
        assertTrue(listBody.contains("\"id\":" + b), listBody);
    }

    @Test
    void urlEncodedQWorks() throws IOException {
        long withPercent = createOk("100% real", "d").id();
        app.clock.advance(Duration.ofSeconds(1));
        long other = createOk("plain", "d").id();

        TestApp.Response response = app.get("/api/notes?q=%25");

        assertEquals(200, response.status(), response.body());
        String body = response.body();
        assertTrue(body.contains("\"id\":" + withPercent), body);
        assertFalse(body.contains("\"id\":" + other), body);
        assertEquals(1, body.split("\"id\":", -1).length - 1, body);
    }

    // ---- GET /api/notes?q=... (additional integration coverage) ----

    @Test
    void get_collection_with_q_filters_results() throws IOException {
        long titleMatch = createOk("FindMe", "nothing").id();
        app.clock.advance(Duration.ofSeconds(1));
        long descriptionMatch = createOk("other", "Has KEYWORD inside").id();
        app.clock.advance(Duration.ofSeconds(1));
        long noMatch = createOk("irrelevant", "another note").id();

        TestApp.Response response = app.get("/api/notes?q=keyword");

        assertEquals(200, response.status(), response.body());
        String body = response.body();
        assertTrue(body.contains("\"id\":" + titleMatch), body);
        assertTrue(body.contains("\"id\":" + descriptionMatch), body);
        assertFalse(body.contains("\"id\":" + noMatch), body);
        assertEquals(2, body.split("\"id\":", -1).length - 1, body);
    }

    @Test
    void get_collection_with_blank_q_returns_all() throws IOException {
        long a = createOk("one", "d").id();
        app.clock.advance(Duration.ofSeconds(1));
        long b = createOk("two", "d").id();

        String listBody = app.get("/api/notes").body();

        TestApp.Response response = app.get("/api/notes?q=   ");

        assertEquals(200, response.status(), response.body());
        assertEquals(listBody, response.body());
        assertTrue(response.body().contains("\"id\":" + a), response.body());
        assertTrue(response.body().contains("\"id\":" + b), response.body());
    }

    @Test
    void get_collection_with_multiple_q_returns_400() throws IOException {
        createOk("one", "d");
        TestApp.Response response = app.get("/api/notes?q=a&q=b");

        assertEquals(400, response.status(), response.body());
        assertTrue(response.body().contains("MALFORMED_REQUEST"), response.body());
    }

    @Test
    void get_collection_with_unknown_param_returns_400() throws IOException {
        createOk("one", "d");
        TestApp.Response response = app.get("/api/notes?x=1");

        assertEquals(400, response.status(), response.body());
        assertTrue(response.body().contains("MALFORMED_REQUEST"), response.body());
    }

    @Test
    void get_collection_with_param_missing_equals_returns_400() throws IOException {
        createOk("one", "d");
        TestApp.Response response = app.get("/api/notes?q");

        assertEquals(400, response.status(), response.body());
        assertTrue(response.body().contains("MALFORMED_REQUEST"), response.body());
    }

    @Test
    void get_collection_with_url_encoded_q_decodes() throws IOException {
        long match = createOk("hello world", "d").id();
        app.clock.advance(Duration.ofSeconds(1));
        long other = createOk("hello", "world").id();

        TestApp.Response response = app.get("/api/notes?q=hello%20world");

        assertEquals(200, response.status(), response.body());
        String body = response.body();
        assertTrue(body.contains("\"id\":" + match), body);
        assertFalse(body.contains("\"id\":" + other), body);
        assertEquals(1, body.split("\"id\":", -1).length - 1, body);
    }

    @Test
    void get_collection_with_q_percent_does_not_match_all() throws IOException {
        long hasPercent = createOk("100% real", "d").id();
        app.clock.advance(Duration.ofSeconds(1));
        long noPercent = createOk("plain", "d").id();

        TestApp.Response response = app.get("/api/notes?q=%25");

        assertEquals(200, response.status(), response.body());
        String body = response.body();
        assertTrue(body.contains("\"id\":" + hasPercent), body);
        assertFalse(body.contains("\"id\":" + noPercent), body);
        assertEquals(1, body.split("\"id\":", -1).length - 1, body);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/notes?q=%E0%A4", "/api/notes?=x", "/api/notes?&&"})
    void malformedQueryStringIs400MalformedRequest(String path) throws IOException {
        TestApp.Response response = app.get(path);

        assertEquals(400, response.status(), path);
        assertTrue(response.body().contains("MALFORMED_REQUEST"), response.body());
    }

    @Test
    void listIsNewestFirst() throws IOException {
        long first = createOk("first", "d").id();
        app.clock.advance(Duration.ofSeconds(1));
        long second = createOk("second", "d").id();
        app.clock.advance(Duration.ofSeconds(1));
        long third = createOk("third", "d").id();

        String body = app.get("/api/notes").body();

        int a = body.indexOf("\"id\":" + third);
        int b = body.indexOf("\"id\":" + second);
        int c = body.indexOf("\"id\":" + first);
        assertTrue(a >= 0 && a < b && b < c, body);
    }

    @Test
    void valuesAreStoredTrimmed() throws IOException {
        TestApp.Response created = createOk("  padded  ", "\n body \t");

        assertTrue(created.body().contains("\"title\":\"padded\""));
        assertTrue(created.body().contains("\"description\":\"body\""));
    }

    // ---- validation ----

    @Test
    void createValidationErrorsNameTheFieldAndStoreNothing() throws IOException {
        String[] bodies = {
                TestApp.noteJson("", "d"),
                TestApp.noteJson("   ", "d"),
                TestApp.noteJson("t", ""),
                TestApp.noteJson("t", " \n\t "),
                TestApp.noteJson("t".repeat(101), "d"),
                TestApp.noteJson("t", "d".repeat(2001)),
                "{\"description\":\"d\"}",
                "{\"title\":\"t\"}",
                "{}"};
        String[] fields = {"title", "title", "description", "description", "title", "description", "title",
                "description", "title"};

        for (int i = 0; i < bodies.length; i++) {
            TestApp.Response response = app.createRaw(bodies[i], nextKey());
            assertEquals(400, response.status(), bodies[i]);
            assertTrue(response.body().contains("VALIDATION_FAILED"), response.body());
            assertTrue(response.body().contains("\"" + fields[i] + "\":"), response.body());
            // Only "{}" is expected to report both fields; every other body reports exactly one.
            String other = fields[i].equals("title") ? "description" : "title";
            if (!bodies[i].equals("{}")) {
                assertFalse(response.body().contains("\"" + other + "\":\""), response.body());
            }
        }
        assertEquals("[]", app.get("/api/notes").body());
    }

    @Test
    void updateWithMissingFieldsReportsExactlyTheMissingFieldsAndKeepsTheNote() throws IOException {
        TestApp.Response created = createOk("keep", "me");
        long id = created.id();
        String stored = app.get("/api/notes/" + id).body();

        TestApp.Response missingTitle = app.updateRaw(id, "{\"description\":\"d\"}");
        assertEquals(400, missingTitle.status(), missingTitle.body());
        assertTrue(missingTitle.body().contains("VALIDATION_FAILED"), missingTitle.body());
        assertTrue(missingTitle.body().contains("\"title\":\"Title is required.\""), missingTitle.body());
        assertFalse(missingTitle.body().contains("\"description\":\""), missingTitle.body());
        assertEquals(stored, app.get("/api/notes/" + id).body());

        TestApp.Response missingDescription = app.updateRaw(id, "{\"title\":\"t\"}");
        assertEquals(400, missingDescription.status(), missingDescription.body());
        assertTrue(missingDescription.body().contains("VALIDATION_FAILED"), missingDescription.body());
        assertTrue(missingDescription.body().contains("\"description\":\"Description is required.\""),
                missingDescription.body());
        assertFalse(missingDescription.body().contains("\"title\":\""), missingDescription.body());
        assertEquals(stored, app.get("/api/notes/" + id).body());

        TestApp.Response both = app.updateRaw(id, "{}");
        assertEquals(400, both.status(), both.body());
        assertTrue(both.body().contains("VALIDATION_FAILED"), both.body());
        assertTrue(both.body().contains("\"title\":\"Title is required.\""), both.body());
        assertTrue(both.body().contains("\"description\":\"Description is required.\""), both.body());
        assertEquals(stored, app.get("/api/notes/" + id).body());
    }

    @Test
    void bothInvalidFieldsAreReportedTogether() throws IOException {
        TestApp.Response response = app.createRaw("{}", nextKey());

        assertEquals(400, response.status());
        assertTrue(response.body().contains("\"title\":\"Title is required.\""));
        assertTrue(response.body().contains("\"description\":\"Description is required.\""));
    }

    @Test
    void updateValidationErrorsLeaveStoredDataUnchanged() throws IOException {
        TestApp.Response created = createOk("keep", "me");
        long id = created.id();
        String[] bodies = {
                TestApp.noteJson("", "d"),
                TestApp.noteJson("t", "   "),
                TestApp.noteJson("t".repeat(101), "d"),
                TestApp.noteJson("t", "d".repeat(2001)),
                "{\"title\":\"only\"}"};

        for (String body : bodies) {
            TestApp.Response response = app.updateRaw(id, body);
            assertEquals(400, response.status(), body);
            assertTrue(response.body().contains("VALIDATION_FAILED"));
        }

        assertEquals(created.body(), app.get("/api/notes/" + id).body());
    }

    @Test
    void emojiAtTheLimitAreAcceptedThroughTheApi() throws IOException {
        TestApp.Response response = createOk(EMOJI.repeat(100), EMOJI.repeat(2000));

        TestApp.Response got = app.get("/api/notes/" + response.id());
        assertEquals(200, got.status());
        assertTrue(got.body().contains(EMOJI.repeat(100)));
        assertTrue(got.body().contains(EMOJI.repeat(2000)));
        assertEquals(200, app.update(response.id(), EMOJI.repeat(100), EMOJI.repeat(2000)).status());
    }

    @Test
    void emojiOneOverTheLimitAreRejectedWithTheFieldNamed() throws IOException {
        TestApp.Response title = app.create(EMOJI.repeat(101), "d", nextKey());
        TestApp.Response description = app.create("t", EMOJI.repeat(2001), nextKey());

        assertEquals(400, title.status());
        assertTrue(title.body().contains("\"title\":\"Title must be at most 100 characters.\""));
        assertFalse(title.body().contains("\"description\":\""));
        assertEquals(400, description.status());
        assertTrue(description.body().contains("\"description\":\"Description must be at most 2000 characters.\""));
        assertEquals("[]", app.get("/api/notes").body());
    }

    // ---- not found and routing ----

    @Test
    void putAndDeleteOfUnknownIdReturnTheSame404() throws IOException {
        TestApp.Response put = app.update(999, "t", "d");
        TestApp.Response delete = app.delete(999);

        assertEquals(404, put.status());
        assertEquals(404, delete.status());
        assertEquals(put.body(), delete.body());
        assertTrue(put.body().contains("\"code\":\"NOT_FOUND\""));
        assertTrue(put.body().contains("Note not found."));
        assertEquals(404, app.get("/api/notes/999").status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/notes/abc", "/api/notes/-1", "/api/notes/99999999999999999999999",
            "/api/notesfoo", "/api/notes/", "/api/notes/1/x", "/api/other", "/api/notes/1.5", "/api/notes/%31"})
    void unknownRoutesAndBadIdsAreNotFound(String path) throws IOException {
        for (String method : new String[] {"GET", "DELETE"}) {
            TestApp.Response response = app.send(method, path, null, Map.of());
            assertEquals(404, response.status(), method + " " + path);
        }
        assertEquals(404, app.send("PUT", path, TestApp.noteJson("t", "d"), JSON).status(), path);
    }

    @Test
    void unsupportedMethodsAre405WithAllowHeader() throws IOException {
        for (String method : new String[] {"HEAD", "OPTIONS", "PATCH"}) {
            TestApp.Response collection = app.send(method, "/api/notes", null, Map.of());
            assertEquals(405, collection.status(), method);
            assertEquals("GET, POST", collection.header("Allow"));
            TestApp.Response item = app.send(method, "/api/notes/1", null, Map.of());
            assertEquals(405, item.status(), method);
            assertEquals("GET, PUT, DELETE", item.header("Allow"));
        }
        assertEquals(405, app.send("PUT", "/api/notes", "{}", JSON).status());
        assertEquals(405, app.send("DELETE", "/api/notes", null, Map.of()).status());
        assertEquals(405, app.send("POST", "/api/notes/1", "{}", JSON).status());
    }

    // ---- media type, size, malformed ----

    @Test
    void wrongMediaTypeIs415AndJsonWithCharsetIsAccepted() throws IOException {
        for (String type : new String[] {"text/plain", "application/x-www-form-urlencoded"}) {
            TestApp.Response response = app.send("POST", "/api/notes", TestApp.noteJson("t", "d"),
                    Map.of("Content-Type", type, "Idempotency-Key", nextKey()));
            assertEquals(415, response.status(), type);
        }
        TestApp.Response noType = app.send("POST", "/api/notes", TestApp.noteJson("t", "d"),
                Map.of("Idempotency-Key", nextKey()));
        assertEquals(415, noType.status());
        assertEquals(415, app.send("PUT", "/api/notes/1", TestApp.noteJson("t", "d"),
                Map.of("Content-Type", "text/plain")).status());

        TestApp.Response ok = app.send("POST", "/api/notes", TestApp.noteJson("t", "d"),
                Map.of("Content-Type", "application/json; charset=utf-8", "Idempotency-Key", nextKey()));
        assertEquals(201, ok.status(), ok.body());
    }

    @Test
    void oversizedBodyWithContentLengthIs413() throws IOException {
        String big = TestApp.noteJson("t", "d".repeat(40 * 1024));

        TestApp.Response response = app.createRaw(big, nextKey());

        assertEquals(413, response.status());
        assertTrue(response.body().contains("PAYLOAD_TOO_LARGE"));
        assertEquals(200, app.get("/api/notes").status());
    }

    @Test
    void oversizedChunkedBodyIs413() throws IOException {
        byte[] big = TestApp.noteJson("t", "d".repeat(40 * 1024)).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(app.url("/api/notes")))
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", nextKey())
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(big)))
                .build();

        TestApp.Response response = app.execute(request);

        assertEquals(413, response.status());
        assertEquals(200, app.get("/api/notes").status());
        assertEquals("[]", app.get("/api/notes").body());
    }

    @Test
    void bodyJustUnderTheCapIsStillProcessed() throws IOException {
        // 32 KB cap is on bytes; the validator then rejects the long description with 400, not 413.
        TestApp.Response response = app.create("t", "d".repeat(30 * 1024), nextKey());

        assertEquals(400, response.status());
        assertTrue(response.body().contains("VALIDATION_FAILED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "not json",
            "",
            "[]",
            "{\"title\":\"a\",\"description\":\"b\"",
            "{\"title\":\"a\",\"description\":\"b\",\"extra\":\"x\"}",
            "{\"title\":\"a\",\"title\":\"c\",\"description\":\"b\"}",
            "{\"title\":1,\"description\":\"b\"}",
            "{\"title\":null,\"description\":\"b\"}",
            "{\"title\":{\"x\":\"y\"},\"description\":\"b\"}",
            "{\"title\":\"a\",\"description\":\"b\"}x",
            "{\"title\":\"a\",\"description\":\"b\"} {\"title\":\"a\",\"description\":\"b\"}"})
    void malformedOrNonStrictJsonIs400MalformedRequest(String body) throws IOException {
        TestApp.Response create = app.createRaw(body, nextKey());
        TestApp.Response update = app.updateRaw(1, body);

        assertEquals(400, create.status(), body);
        assertTrue(create.body().contains("MALFORMED_REQUEST"), create.body());
        assertEquals(400, update.status(), body);
        assertTrue(update.body().contains("MALFORMED_REQUEST"), update.body());
        assertEquals("[]", app.get("/api/notes").body());
    }

    // ---- idempotency ----

    @Test
    void missingOrBadIdempotencyKeyIs400() throws IOException {
        TestApp.Response missing = app.createRaw(TestApp.noteJson("t", "d"), null);
        TestApp.Response bad = app.createRaw(TestApp.noteJson("t", "d"), "bad key!");
        TestApp.Response tooLong = app.createRaw(TestApp.noteJson("t", "d"), "k".repeat(65));

        for (TestApp.Response response : new TestApp.Response[] {missing, bad, tooLong}) {
            assertEquals(400, response.status());
            assertTrue(response.body().contains("MISSING_IDEMPOTENCY_KEY"));
        }
        assertEquals("[]", app.get("/api/notes").body());
    }

    @Test
    void sameKeyAndPayloadReplaysWith200AndSameId() throws IOException {
        TestApp.Response first = app.create("t", "d", "dup-key");
        TestApp.Response second = app.create("t", "d", "dup-key");

        assertEquals(201, first.status());
        assertEquals(200, second.status());
        assertEquals(first.id(), second.id());
        assertEquals(first.body(), second.body());
        assertNull(second.header("Location"));
        assertEquals(1, app.get("/api/notes").body().split("\"id\":", -1).length - 1);
    }

    @Test
    void sameKeyWithDifferentPayloadIs409() throws IOException {
        app.create("t", "d", "dup-key");

        TestApp.Response conflict = app.create("t", "other", "dup-key");

        assertEquals(409, conflict.status());
        assertTrue(conflict.body().contains("IDEMPOTENCY_KEY_REUSED"));
        assertEquals(1, app.get("/api/notes").body().split("\"id\":", -1).length - 1);
    }

    @Test
    void identicalContentWithDifferentKeysCreatesTwoNotes() throws IOException {
        long a = createOk("same", "same").id();
        long b = createOk("same", "same").id();

        assertNotEquals(a, b);
    }

    // ---- host, origin, headers ----

    @Test
    void hostMismatchIsForbiddenOnApiAndStaticPaths() throws IOException {
        String api = app.raw("GET /api/notes HTTP/1.1\r\nHost: evil.example:" + app.port
                + "\r\nConnection: close\r\n\r\n");
        String wrongPort = app.raw("GET /api/notes HTTP/1.1\r\nHost: localhost:" + (app.port + 1)
                + "\r\nConnection: close\r\n\r\n");
        String page = app.raw("GET / HTTP/1.1\r\nHost: evil.example\r\nConnection: close\r\n\r\n");

        assertTrue(api.startsWith("HTTP/1.1 403"), api);
        assertTrue(wrongPort.startsWith("HTTP/1.1 403"), wrongPort);
        assertTrue(page.startsWith("HTTP/1.1 403"), page);
        assertTrue(api.contains("FORBIDDEN_ORIGIN"));
        assertEquals(200, app.get("/api/notes").status());
    }

    @Test
    void foreignOrNullOriginIsRejectedOnWritesAndAbsentOriginIsAccepted() throws IOException {
        long id = createOk("t", "d").id();
        for (String origin : new String[] {"null", "http://evil.example", "http://localhost:1"}) {
            Map<String, String> post = Map.of("Content-Type", "application/json", "Idempotency-Key", nextKey(),
                    "Origin", origin);
            Map<String, String> put = Map.of("Content-Type", "application/json", "Origin", origin);
            assertEquals(403, app.send("POST", "/api/notes", TestApp.noteJson("x", "y"), post).status(), origin);
            assertEquals(403, app.send("PUT", "/api/notes/" + id, TestApp.noteJson("x", "y"), put).status(), origin);
            assertEquals(403, app.send("DELETE", "/api/notes/" + id, null, Map.of("Origin", origin)).status(),
                    origin);
        }
        assertEquals("t", firstTitle(app.get("/api/notes/" + id).body()));

        Map<String, String> own = Map.of("Content-Type", "application/json", "Idempotency-Key", nextKey(),
                "Origin", "http://localhost:" + app.port);
        assertEquals(201, app.send("POST", "/api/notes", TestApp.noteJson("x", "y"), own).status());
        assertEquals(204, app.delete(id).status());
    }

    private static String firstTitle(String body) {
        int start = body.indexOf("\"title\":\"") + 9;
        return body.substring(start, body.indexOf('"', start));
    }

    @Test
    void securityHeadersArePresent() throws IOException {
        TestApp.Response api = app.get("/api/notes");
        TestApp.Response error = app.get("/api/notes/999");
        TestApp.Response page = app.get("/");

        for (TestApp.Response response : new TestApp.Response[] {api, error, page}) {
            assertEquals("nosniff", response.header("X-Content-Type-Options"));
            assertEquals("default-src 'self'; script-src 'self'; object-src 'none'; frame-ancestors 'none'; "
                    + "base-uri 'none'; form-action 'self'", response.header("Content-Security-Policy"));
        }
        assertEquals("no-store", api.header("Cache-Control"));
        assertEquals("no-store", error.header("Cache-Control"));
        assertEquals("application/json; charset=utf-8", api.header("Content-Type"));
    }

    // ---- robustness ----

    @Test
    void scriptTextRoundTripsUnmodified() throws IOException {
        String payload = "<script>alert(1)</script> <img src=x onerror=alert(1)> \"q\" \\ & ' é " + EMOJI;

        TestApp.Response created = createOk(payload, payload);

        TestApp.Response got = app.get("/api/notes/" + created.id());
        assertTrue(got.body().contains("<script>alert(1)</script>"));
        assertTrue(got.body().contains("<img src=x onerror=alert(1)>"));
        assertTrue(got.body().contains("é " + EMOJI));
    }

    @Test
    void serverKeepsAnsweringAfterBadRequests() throws IOException {
        app.createRaw("garbage", nextKey());
        app.send("POST", "/api/notes", "x", Map.of("Content-Type", "text/plain"));
        app.send("BREW", "/api/notes", null, Map.of());
        app.raw("GARBAGE\r\n\r\n");
        app.raw("GET /api/notes HTTP/1.1\r\nHost: evil\r\nConnection: close\r\n\r\n");

        assertEquals(200, app.get("/api/notes").status());
        assertEquals(201, app.create("still", "works", nextKey()).status());
    }

    @Test
    void unexpectedFailureGivesGeneric500AndServerKeepsServing() throws IOException {
        createOk("secret title", "secret description");
        app.database.close();

        TestApp.Response response = app.get("/api/notes");

        assertEquals(500, response.status());
        assertEquals("{\"error\":{\"code\":\"INTERNAL_ERROR\",\"message\":\"An unexpected error occurred.\"}}",
                response.body());
        assertFalse(response.body().contains("secret"));
        assertEquals(200, app.get("/").status());
        assertEquals(500, app.get("/api/notes").status());
    }
}