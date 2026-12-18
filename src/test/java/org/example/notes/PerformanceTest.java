package org.example.notes;

import org.example.notes.persistence.NoteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * REQ-030 (A-004): each of create, list, view, update and delete completes in under 2000 ms with 1000 notes stored, on
 * a file database in a temporary directory (never ./data), through the real HTTP stack. Method (architecture 11.1):
 * 1000 notes are seeded through the repository (not timed); per operation 20 warm-up iterations are discarded, then 20
 * measured iterations; the assertion is on the maximum against the REQ-030 limit. Min, median and max per operation are
 * printed for the verifier. The list is unpaged by design, so it returns all notes.
 */
class PerformanceTest {

    private static final long LIMIT_MILLIS = 2000;
    private static final int SEEDED_NOTES = 1000;
    private static final int WARMUP = 20;
    private static final int MEASURED = 20;
    private static final String SEED_FINGERPRINT = "a".repeat(64);

    @TempDir
    Path tempDir;

    /** One HTTP call for iteration i; the iteration index lets create use a fresh key and delete a fresh id. */
    @FunctionalInterface
    private interface Call {
        HttpResponse<String> run(int iteration) throws Exception;
    }

    @Test
    @DisplayName("REQ-030: every operation's maximum over 20 measured iterations is under 2000 ms with 1000 notes")
    void everyOperationIsFasterThanTwoSecondsWith1000Notes() throws Exception {
        String url = "jdbc:h2:file:" + tempDir.resolve("perf").toAbsolutePath().toString().replace('\\', '/');
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(NotesApplication.class)
                .web(WebApplicationType.SERVLET)
                .run("--spring.datasource.url=" + url, "--server.port=0", "--spring.main.banner-mode=off")) {
            int port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
            ObjectMapper json = context.getBean(ObjectMapper.class);
            seed(context.getBean(NoteRepository.class));
            HttpClient client = HttpClient.newHttpClient();
            int total = WARMUP + MEASURED;

            Map<String, List<Long>> timings = new LinkedHashMap<>();
            List<Long> createdIds = new ArrayList<>();

            timings.put("create", measure(201, i -> {
                HttpResponse<String> response = send(client, port, "POST", "/api/notes", "perf-key-" + i,
                        "{\"title\":\"perf " + i + "\",\"description\":\"perf\"}");
                if (response.statusCode() == 201) {
                    createdIds.add(json.readTree(response.body()).get("id").asLong());
                }
                return response;
            }));
            assertThat(createdIds).hasSize(total);

            timings.put("list(" + (SEEDED_NOTES + total) + ")", measure(200, i -> {
                HttpResponse<String> response = send(client, port, "GET", "/api/notes", null, null);
                assertThat(json.readTree(response.body()).size()).isEqualTo(SEEDED_NOTES + total);
                return response;
            }));

            timings.put("view", measure(200, i ->
                    send(client, port, "GET", "/api/notes/" + createdIds.get(i), null, null)));

            timings.put("update", measure(200, i ->
                    send(client, port, "PUT", "/api/notes/" + createdIds.get(i), null,
                            "{\"title\":\"perf updated " + i + "\",\"description\":\"perf updated\"}")));

            timings.put("delete", measure(204, i ->
                    send(client, port, "DELETE", "/api/notes/" + createdIds.get(i), null, null)));

            timings.forEach((operation, millis) -> System.out.printf(
                    "PERFORMANCE %s (ms, %d measured after %d warm-up, %d notes seeded): min=%d median=%d max=%d%n",
                    operation, MEASURED, WARMUP, SEEDED_NOTES, Collections.min(millis), median(millis),
                    Collections.max(millis)));

            timings.forEach((operation, millis) -> assertThat(Collections.max(millis))
                    .as("%s maximum %s ms", operation, millis).isLessThan(LIMIT_MILLIS));
        }
    }

    private static void seed(NoteRepository repository) {
        // Seeding goes through the repository and is not part of the measurement.
        for (int i = 0; i < SEEDED_NOTES; i++) {
            repository.insertIdempotent("seed-" + i, SEED_FINGERPRINT, "Seed note " + i,
                    "Seed description " + i + " " + "x".repeat(200));
        }
        assertThat(repository.findAllSummaries()).hasSize(SEEDED_NOTES);
    }

    /** Runs WARMUP discarded iterations, then MEASURED timed ones; every response must have the expected status. */
    private static List<Long> measure(int expectedStatus, Call call) throws Exception {
        List<Long> millis = new ArrayList<>();
        for (int i = 0; i < WARMUP + MEASURED; i++) {
            long start = System.nanoTime();
            HttpResponse<String> response = call.run(i);
            long elapsed = (System.nanoTime() - start) / 1_000_000;
            assertThat(response.statusCode()).as("iteration %d", i).isEqualTo(expectedStatus);
            if (i >= WARMUP) {
                millis.add(elapsed);
            }
        }
        return millis;
    }

    private static long median(List<Long> values) {
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get(sorted.size() / 2);
    }

    private static HttpResponse<String> send(HttpClient client, int port, String method, String path, String key,
                                             String body) throws Exception {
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
}
