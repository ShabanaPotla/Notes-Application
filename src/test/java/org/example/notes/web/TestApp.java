package org.example.notes.web;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.example.notes.NotesApplication;
import org.example.notes.TestClock;
import org.example.notes.persistence.Database;

/** Real server on a free port with an in-memory database, plus small HTTP helpers. */
final class TestApp implements AutoCloseable {

    record Response(int status, String body, HttpHeaders headers) {
        String header(String name) {
            return headers.firstValue(name).orElse(null);
        }

        long id() {
            Matcher m = Pattern.compile("\"id\":(\\d+)").matcher(body);
            if (!m.find()) {
                throw new AssertionError("no id in " + body);
            }
            return Long.parseLong(m.group(1));
        }
    }

    final Database database;
    final TestClock clock = new TestClock();
    final NotesApplication application;
    final int port;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    TestApp() throws IOException {
        this(Database.inMemory("api-" + UUID.randomUUID()));
    }

    TestApp(Database database) throws IOException {
        this.database = database;
        this.application = NotesApplication.start(database, 0, clock);
        this.port = application.port();
    }

    String url(String path) {
        return "http://localhost:" + port + path;
    }

    static String jsonString(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    static String noteJson(String title, String description) {
        return "{\"title\":" + jsonString(title) + ",\"description\":" + jsonString(description) + "}";
    }

    Response send(String method, String path, String body, Map<String, String> headers) throws IOException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url(path)))
                .timeout(Duration.ofSeconds(10))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        headers.forEach(builder::header);
        return execute(builder.build());
    }

    Response execute(HttpRequest request) throws IOException {
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body(), response.headers());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    Response get(String path) throws IOException {
        return send("GET", path, null, Map.of());
    }

    Response create(String title, String description, String key) throws IOException {
        return createRaw(noteJson(title, description), key);
    }

    Response createRaw(String body, String key) throws IOException {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        if (key != null) {
            headers.put("Idempotency-Key", key);
        }
        return send("POST", "/api/notes", body, headers);
    }

    Response update(long id, String title, String description) throws IOException {
        return updateRaw(id, noteJson(title, description));
    }

    Response updateRaw(long id, String body) throws IOException {
        return send("PUT", "/api/notes/" + id, body, Map.of("Content-Type", "application/json"));
    }

    Response delete(long id) throws IOException {
        return send("DELETE", "/api/notes/" + id, null, Map.of());
    }

    /** Sends raw bytes over a socket so the test controls the Host header. Returns the whole response. */
    String raw(String request) throws IOException {
        try (Socket socket = new Socket(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), port)) {
            socket.setSoTimeout(10_000);
            OutputStream out = socket.getOutputStream();
            out.write(request.getBytes(StandardCharsets.UTF_8));
            out.flush();
            InputStream in = socket.getInputStream();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Override
    public void close() {
        application.stop(1);
    }
}
