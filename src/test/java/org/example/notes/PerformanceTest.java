package org.example.notes;

import org.example.notes.persistence.NoteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * REQ-009 (A-004): each of the five operations completes in under 2000 ms with about 1000 notes stored, on a file
 * database in a temporary directory, through the real HTTP stack. The list is unpaged by design (single user,
 * personal scale), so the list operation returns all 1000 notes.
 */
class PerformanceTest {

    private static final long LIMIT_MILLIS = 2000;
    private static final int SEEDED_NOTES = 1000;

    @TempDir
    Path tempDir;

    @Test
    void everyOperationIsFasterThanTwoSecondsWith1000Notes() throws Exception {
        String url = "jdbc:h2:file:" + tempDir.resolve("perf").toAbsolutePath().toString().replace('\\', '/');
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(NotesApplication.class)
                .web(WebApplicationType.SERVLET)
                .run("--spring.datasource.url=" + url, "--server.port=0", "--spring.main.banner-mode=off")) {
            int port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
            seed(context);
            HttpClient client = HttpClient.newHttpClient();

            // One warm-up call so class loading and the connection pool are not measured.
            send(client, port, "GET", "/api/notes", null);

            Map<String, Long> timings = new LinkedHashMap<>();
            HttpResponse<String> created = timed(timings, "create", client, port, "POST", "/api/notes",
                    "{\"title\":\"perf\",\"description\":\"perf\"}");
            assertThat(created.statusCode()).isEqualTo(201);
            String id = created.body().replaceAll(".*\"id\":(\\d+).*", "$1");

            HttpResponse<String> list = timed(timings, "list(1001)", client, port, "GET", "/api/notes", null);
            assertThat(list.statusCode()).isEqualTo(200);
            assertThat(list.body().split("\"id\"", -1).length - 1).isEqualTo(SEEDED_NOTES + 1);

            assertThat(timed(timings, "view", client, port, "GET", "/api/notes/" + id, null).statusCode())
                    .isEqualTo(200);
            assertThat(timed(timings, "update", client, port, "PUT", "/api/notes/" + id,
                    "{\"title\":\"perf2\",\"description\":\"perf2\"}").statusCode()).isEqualTo(200);
            assertThat(timed(timings, "delete", client, port, "DELETE", "/api/notes/" + id, null).statusCode())
                    .isEqualTo(204);

            System.out.println("PERFORMANCE timings (ms) with " + SEEDED_NOTES + " seeded notes: " + timings);
            timings.forEach((operation, millis) -> assertThat(millis)
                    .as("%s took %d ms", operation, millis).isLessThan(LIMIT_MILLIS));
        }
    }

    private static void seed(ConfigurableApplicationContext context) {
        JdbcClient jdbc = context.getBean(JdbcClient.class);
        // Direct batch insert; seeding is not part of the measurement.
        for (int i = 0; i < SEEDED_NOTES; i++) {
            jdbc.sql("INSERT INTO note (title, description) VALUES (:t, :d)")
                    .param("t", "Seed note " + i)
                    .param("d", "Seed description " + i + " " + "x".repeat(200))
                    .update();
        }
        assertThat(context.getBean(NoteRepository.class).findAll()).hasSize(SEEDED_NOTES);
    }

    private static HttpResponse<String> timed(Map<String, Long> timings, String name, HttpClient client, int port,
                                              String method, String path, String body) throws Exception {
        long start = System.nanoTime();
        HttpResponse<String> response = send(client, port, method, path, body);
        timings.put(name, (System.nanoTime() - start) / 1_000_000);
        return response;
    }

    private static HttpResponse<String> send(HttpClient client, int port, String method, String path, String body)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
