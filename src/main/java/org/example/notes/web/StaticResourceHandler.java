package org.example.notes.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/** Serves a fixed whitelist of classpath resources; no filesystem mapping. GET only. */
public class StaticResourceHandler implements HttpHandler {

    private record Asset(byte[] content, String contentType) {
    }

    private final RequestGuard guard;
    private final ErrorMapper errors;
    private final Map<String, Asset> assets;

    public StaticResourceHandler(RequestGuard guard, ErrorMapper errors) {
        this.guard = guard;
        this.errors = errors;
        Asset index = load("/static/index.html", "text/html; charset=utf-8");
        Asset script = load("/static/app.js", "text/javascript; charset=utf-8");
        Asset style = load("/static/style.css", "text/css; charset=utf-8");
        this.assets = Map.of("/", index, "/index.html", index, "/app.js", script, "/style.css", style);
    }

    private static Asset load(String resource, String contentType) {
        try (InputStream in = StaticResourceHandler.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing classpath resource " + resource);
            }
            return new Asset(in.readAllBytes(), contentType);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read classpath resource " + resource, e);
        }
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            guard.checkHost(exchange.getRequestHeaders().getFirst("Host"));
            Asset asset = assets.get(exchange.getRequestURI().getRawPath());
            if (asset == null) {
                throw new RequestRejectedException(404, "NOT_FOUND", "Not found.");
            }
            if (!"GET".equals(exchange.getRequestMethod())) {
                throw new RequestRejectedException(405, "METHOD_NOT_ALLOWED", "Method not allowed.", "GET");
            }
            SecurityHeaders.send(exchange, 200, asset.contentType(), asset.content(), false);
        } catch (Exception e) {
            try {
                SecurityHeaders.sendError(exchange, errors.map(e));
            } catch (IOException | IllegalStateException ignored) {
                // Response already started or client went away; the exchange is closed below.
            }
        } finally {
            exchange.close();
        }
    }
}
