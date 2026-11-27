package org.example.notes.web;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Security headers and the single place that writes responses. */
final class SecurityHeaders {

    static final String CSP = "default-src 'self'; script-src 'self'; object-src 'none'; "
            + "frame-ancestors 'none'; base-uri 'none'; form-action 'self'";

    private SecurityHeaders() {
    }

    /** Adds CSP and nosniff to every response and no-store to API responses. */
    static void apply(Headers headers, boolean api) {
        headers.set("Content-Security-Policy", CSP);
        headers.set("X-Content-Type-Options", "nosniff");
        if (api) {
            headers.set("Cache-Control", "no-store");
        }
    }

    static void send(HttpExchange exchange, int status, String contentType, byte[] body, boolean api)
            throws IOException {
        apply(exchange.getResponseHeaders(), api);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        // A HEAD response must not carry a body; the JDK server rejects writes for it.
        boolean noBody = body.length == 0 || "HEAD".equals(exchange.getRequestMethod());
        exchange.sendResponseHeaders(status, noBody ? -1 : body.length);
        if (!noBody) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
    }

    static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        send(exchange, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8), true);
    }

    static void sendError(HttpExchange exchange, ErrorMapper.ErrorResponse error) throws IOException {
        if (error.allow() != null) {
            exchange.getResponseHeaders().set("Allow", error.allow());
        }
        sendJson(exchange, error.status(), error.body());
    }
}
