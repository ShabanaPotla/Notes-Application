package org.example.notes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Parallel creates with the same key. A 503 or a timeout fails the test; assertions are never relaxed. */
class IdempotencyConcurrencyTest {

    private static final int THREADS = 8;

    private TestApp app;
    private ExecutorService pool;

    @BeforeEach
    void setUp() throws IOException {
        app = new TestApp();
        pool = Executors.newFixedThreadPool(THREADS);
    }

    @AfterEach
    void tearDown() {
        pool.shutdownNow();
        app.close();
    }

    private List<TestApp.Response> runParallel(List<String> bodies, String key) throws Exception {
        CountDownLatch ready = new CountDownLatch(bodies.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<TestApp.Response>> futures = new ArrayList<>();
        for (String body : bodies) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                if (!go.await(30, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("start barrier timed out");
                }
                return app.createRaw(body, key);
            }));
        }
        assertTrue(ready.await(30, TimeUnit.SECONDS), "threads did not become ready");
        go.countDown();
        List<TestApp.Response> responses = new ArrayList<>();
        for (Future<TestApp.Response> future : futures) {
            responses.add(future.get(60, TimeUnit.SECONDS));
        }
        return responses;
    }

    private int count(String table) throws SQLException {
        try (Connection connection = app.database.connection();
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rows.next();
            return rows.getInt(1);
        }
    }

    @Test
    void samePayloadCreatesExactlyOneNote() throws Exception {
        String body = TestApp.noteJson("parallel", "same payload");

        List<TestApp.Response> responses = runParallel(java.util.Collections.nCopies(THREADS, body), "same-key");

        long created = responses.stream().filter(r -> r.status() == 201).count();
        long replays = responses.stream().filter(r -> r.status() == 200).count();
        assertEquals(1, created, responses.toString());
        assertEquals(THREADS - 1, replays, responses.toString());
        long id = responses.get(0).id();
        for (TestApp.Response response : responses) {
            assertEquals(id, response.id());
        }
        assertEquals(1, count("note"));
        assertEquals(1, count("idempotency_key"));
    }

    @Test
    void differentPayloadsWithSameKeyGiveOneCreateAndNoDuplicates() throws Exception {
        List<String> bodies = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            bodies.add(TestApp.noteJson("payload " + i, "different"));
        }

        List<TestApp.Response> responses = runParallel(bodies, "diff-key");

        long created = responses.stream().filter(r -> r.status() == 201).count();
        assertEquals(1, created, responses.toString());
        for (TestApp.Response response : responses) {
            assertTrue(response.status() == 201 || response.status() == 409 || response.status() == 200,
                    "unexpected status " + response.status() + " " + response.body());
        }
        assertEquals(1, count("note"));
        assertEquals(1, count("idempotency_key"));
    }
}
