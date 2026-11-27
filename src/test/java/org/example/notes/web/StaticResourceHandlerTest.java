package org.example.notes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class StaticResourceHandlerTest {

    private TestApp app;

    @BeforeEach
    void setUp() throws IOException {
        app = new TestApp();
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    private String rawGet(String path, String host) throws IOException {
        return app.raw("GET " + path + " HTTP/1.1\r\nHost: " + host + "\r\nConnection: close\r\n\r\n");
    }

    @ParameterizedTest
    @CsvSource({
            "/, text/html; charset=utf-8",
            "/index.html, text/html; charset=utf-8",
            "/app.js, text/javascript; charset=utf-8",
            "/style.css, text/css; charset=utf-8"})
    void whitelistedFilesAreServedWithContentTypeAndSecurityHeaders(String path, String contentType)
            throws IOException {
        TestApp.Response response = app.get(path);

        assertEquals(200, response.status());
        assertEquals(contentType, response.header("Content-Type"));
        assertEquals("nosniff", response.header("X-Content-Type-Options"));
        assertTrue(response.header("Content-Security-Policy").contains("frame-ancestors 'none'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/secret", "/static/app.js", "/pom.xml", "/index.html/", "/api/other", "/app.js.map"})
    void everythingElseIsNotFound(String path) throws IOException {
        TestApp.Response response = app.get(path);

        assertEquals(404, response.status());
        assertTrue(response.body().contains("NOT_FOUND"));
    }

    @Test
    void pathTraversalIsNotFound() throws IOException {
        String response = rawGet("/../pom.xml", "localhost:" + app.port);

        assertTrue(response.startsWith("HTTP/1.1 404"), response);
    }

    @Test
    void postToStaticPathIs405WithAllowHeader() throws IOException {
        TestApp.Response response = app.send("POST", "/", "x", Map.of());

        assertEquals(405, response.status());
        assertEquals("GET", response.header("Allow"));
    }

    @Test
    void hostMismatchIsForbiddenOnStaticPath() throws IOException {
        String response = rawGet("/", "evil.example:" + app.port);

        assertTrue(response.startsWith("HTTP/1.1 403"), response);
        assertTrue(response.contains("FORBIDDEN_ORIGIN"));
    }
}
