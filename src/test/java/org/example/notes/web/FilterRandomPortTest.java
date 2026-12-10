package org.example.notes.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** 18.4: under RANDOM_PORT the server.port property is not the real port; the filter must use the real local port. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FilterRandomPortTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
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
    void originMustMatchTheRealPort() throws Exception {
        String body = "{\"title\":\"t\",\"description\":\"d\"}";
        HttpResponse<String> good = post(body, "http://127.0.0.1:" + port);
        HttpResponse<String> wrongPort = post(body, "http://127.0.0.1:8080");
        HttpResponse<String> foreign = post(body, "http://evil.example");

        assertThat(good.statusCode()).isEqualTo(201);
        assertThat(wrongPort.statusCode()).isEqualTo(400);
        assertThat(foreign.statusCode()).isEqualTo(400);
    }

    private HttpResponse<String> post(String body, String origin) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/notes"))
                .header("Content-Type", "application/json")
                .header("Origin", origin)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
