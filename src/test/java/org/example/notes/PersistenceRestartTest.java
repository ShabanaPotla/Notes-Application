package org.example.notes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import org.example.notes.persistence.Database;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PersistenceRestartTest {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private static HttpResponse<String> call(HttpRequest request) throws Exception {
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void noteSurvivesStopCloseAndRestartOnTheSameFile(@TempDir Path temp) throws Exception {
        Path file = temp.resolve("notebook");
        TestClock clock = new TestClock();

        NotesApplication first = NotesApplication.start(Database.file(file), 0, clock);
        String created;
        try {
            HttpResponse<String> response = call(HttpRequest.newBuilder(
                            URI.create("http://localhost:" + first.port() + "/api/notes"))
                    .header("Content-Type", "application/json")
                    .header("Idempotency-Key", "restart-key")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"title\":\"Persisted\",\"description\":\"Still here \\u00e9\"}"))
                    .build());
            assertEquals(201, response.statusCode(), response.body());
            created = response.body();
        } finally {
            first.stop(1);
        }

        NotesApplication second = NotesApplication.start(Database.file(file), 0, clock);
        try {
            HttpResponse<String> list = call(HttpRequest.newBuilder(
                    URI.create("http://localhost:" + second.port() + "/api/notes")).build());
            assertEquals(200, list.statusCode());
            assertEquals("[" + created + "]", list.body());
            assertTrue(list.body().contains("Persisted"));
        } finally {
            second.stop(1);
        }
    }
}
