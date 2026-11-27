package org.example.notes.web;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RequestGuardTest {

    private static final int MAX = 100;
    private final RequestGuard guard = new RequestGuard(8080, MAX);

    private static int status(Runnable action) {
        return assertThrows(RequestRejectedException.class, action::run).status();
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost:8080", "127.0.0.1:8080", "LOCALHOST:8080"})
    void matchingHostPasses(String host) {
        assertDoesNotThrow(() -> guard.checkHost(host));
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost:8081", "localhost", "evil.example:8080", "localhost.evil.example:8080",
            "[::1]:8080", "127.0.0.1:80800", " localhost:8080", ""})
    void hostMismatchIsForbidden(String host) {
        assertEquals(403, status(() -> guard.checkHost(host)));
    }

    @Test
    void missingHostIsForbidden() {
        RequestRejectedException e = assertThrows(RequestRejectedException.class, () -> guard.checkHost(null));

        assertEquals(403, e.status());
        assertEquals("FORBIDDEN_ORIGIN", e.code());
    }

    @Test
    void originRules() {
        assertDoesNotThrow(() -> guard.checkOrigin(null));
        assertDoesNotThrow(() -> guard.checkOrigin("http://localhost:8080"));
        assertDoesNotThrow(() -> guard.checkOrigin("http://127.0.0.1:8080"));
        assertEquals(403, status(() -> guard.checkOrigin("null")));
        assertEquals(403, status(() -> guard.checkOrigin("http://evil.example")));
        assertEquals(403, status(() -> guard.checkOrigin("http://localhost:9999")));
        assertEquals(403, status(() -> guard.checkOrigin("https://localhost:8080")));
        assertEquals(403, status(() -> guard.checkOrigin("")));
    }

    @Test
    void mediaTypeIsParsedNotCompared() {
        assertDoesNotThrow(() -> guard.checkContentType("application/json"));
        assertDoesNotThrow(() -> guard.checkContentType("application/json; charset=utf-8"));
        assertDoesNotThrow(() -> guard.checkContentType("Application/JSON ;charset=UTF-8"));
        assertEquals(415, status(() -> guard.checkContentType("text/plain")));
        assertEquals(415, status(() -> guard.checkContentType("application/x-www-form-urlencoded")));
        assertEquals(415, status(() -> guard.checkContentType("multipart/form-data; boundary=x")));
        assertEquals(415, status(() -> guard.checkContentType("application/jsonx")));
        assertEquals(415, status(() -> guard.checkContentType(null)));
    }

    @Test
    void idempotencyKeyFormat() {
        assertEquals("abc-123", guard.requireIdempotencyKey("abc-123"));
        assertEquals("a".repeat(64), guard.requireIdempotencyKey("a".repeat(64)));
        for (String bad : new String[] {null, "", "a".repeat(65), "has space", "semi;colon", "under_score", "é"}) {
            RequestRejectedException e =
                    assertThrows(RequestRejectedException.class, () -> guard.requireIdempotencyKey(bad));
            assertEquals(400, e.status());
            assertEquals("MISSING_IDEMPOTENCY_KEY", e.code());
        }
    }

    @Test
    void bodyUpToTheCapIsRead() throws IOException {
        byte[] body = new byte[MAX];
        java.util.Arrays.fill(body, (byte) 'x');

        assertArrayEquals(body, guard.readBody(new ByteArrayInputStream(body), String.valueOf(MAX)));
        assertArrayEquals(body, guard.readBody(new ByteArrayInputStream(body), null));
    }

    @Test
    void oversizedBodyWithContentLengthIs413() {
        assertEquals(413, status(() -> {
            try {
                guard.readBody(new ByteArrayInputStream(new byte[MAX + 1]), String.valueOf(MAX + 1));
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }));
    }

    @Test
    void oversizedBodyWithoutContentLengthIs413AndIsNotReadFully() {
        ByteArrayInputStream huge = new ByteArrayInputStream(new byte[MAX * 50]);

        assertEquals(413, status(() -> {
            try {
                guard.readBody(huge, null);
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }));
        assertEquals(MAX * 50 - (MAX + 1), huge.available());
    }
}
