package org.example.notes.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CON-001, security hardening (D-7): under RANDOM_PORT the {@code server.port} property is not the real port, so the
 * filter must use the real local port. Full app, in-memory H2 from the test properties, JDK HttpClient.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FilterRandomPortTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    @DisplayName("CON-001 SEC: requests to the real random port are accepted")
    void requestsToTheRealPortAreAccepted() throws Exception {
        HttpResponse<String> list = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/notes")).build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> page = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(port).isPositive().isNotEqualTo(8080);
        assertThat(list.statusCode()).isEqualTo(200);
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.headers().firstValue("Content-Security-Policy")).isPresent();
    }

    @Test
    @DisplayName("CON-001 SEC: the Origin must match the real port")
    void originMustMatchTheRealPort() throws Exception {
        String body = "{\"title\":\"t\",\"description\":\"d\"}";
        HttpResponse<String> good = post(body, "http://127.0.0.1:" + port, "random-port-good");
        HttpResponse<String> wrongPort = post(body, "http://127.0.0.1:8080", "random-port-wrong");
        HttpResponse<String> foreign = post(body, "http://evil.example", "random-port-foreign");

        assertThat(good.statusCode()).isEqualTo(201);
        assertThat(wrongPort.statusCode()).isEqualTo(400);
        assertThat(foreign.statusCode()).isEqualTo(400);
    }

    private HttpResponse<String> post(String body, String origin, String key) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/notes"))
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", key)
                .header("Origin", origin)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
