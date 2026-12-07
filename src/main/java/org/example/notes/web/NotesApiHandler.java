package org.example.notes.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.example.notes.model.CreateResult;
import org.example.notes.model.Note;
import org.example.notes.model.NotFoundException;
import org.example.notes.service.NoteService;

/** Exact-match routing for {@code /api/notes} and {@code /api/notes/{id}}. */
public class NotesApiHandler implements HttpHandler {

    private static final String COLLECTION_PATH = "/api/notes";
    private static final Pattern ITEM_PATH = Pattern.compile("/api/notes/([0-9]+)");
    private static final String COLLECTION_METHODS = "GET, POST";
    private static final String ITEM_METHODS = "GET, PUT, DELETE";

    private final NoteService service;
    private final RequestGuard guard;
    private final Json json;
    private final ErrorMapper errors;

    public NotesApiHandler(NoteService service, RequestGuard guard, Json json, ErrorMapper errors) {
        this.service = service;
        this.guard = guard;
        this.json = json;
        this.errors = errors;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            route(exchange);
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

    private void route(HttpExchange exchange) throws IOException {
        guard.checkHost(exchange.getRequestHeaders().getFirst("Host"));
        String path = exchange.getRequestURI().getRawPath();
        String method = exchange.getRequestMethod();

        if (COLLECTION_PATH.equals(path)) {
            switch (method) {
                case "GET" -> listWithOptionalSearch(exchange);
                case "POST" -> create(exchange);
                default -> throw methodNotAllowed(COLLECTION_METHODS);
            }
            return;
        }
        Matcher item = ITEM_PATH.matcher(path);
        if (item.matches()) {
            long id = parseId(item.group(1));
            switch (method) {
                case "GET" -> SecurityHeaders.sendJson(exchange, 200, json.toJson(service.get(id)));
                case "PUT" -> update(exchange, id);
                case "DELETE" -> delete(exchange, id);
                default -> throw methodNotAllowed(ITEM_METHODS);
            }
            return;
        }
        throw new NotFoundException("Not found.");
    }

    private void listWithOptionalSearch(HttpExchange exchange) throws IOException {
        String q = extractOptionalSingleQueryParam(exchange.getRequestURI().getRawQuery(), "q");

        if (q == null || q.trim().isEmpty()) {
            SecurityHeaders.sendJson(exchange, 200, json.toJson(service.list()));
        } else {
            SecurityHeaders.sendJson(exchange, 200, json.toJson(service.search(q.trim())));
        }
    }

    /**
     * Extracts a single optional query parameter value from a raw query string.
     *
     * <ul>
     *   <li>Unknown keys are ignored.</li>
     *   <li>Duplicates for the requested key are rejected.</li>
     *   <li>Malformed percent-encoding / UTF-8 decode issues are rejected.</li>
     * </ul>
     *
     * @return decoded value if present; otherwise {@code null}.
     */
    private static String extractOptionalSingleQueryParam(String rawQuery, String wantedKey) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return null;
        }

        String found = null;

        String[] parts = rawQuery.split("&", -1);
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }

            String rawKey;
            String rawValue;
            int eq = part.indexOf('=');
            if (eq >= 0) {
                rawKey = part.substring(0, eq);
                rawValue = part.substring(eq + 1);
            } else {
                rawKey = part;
                rawValue = "";
            }

            final String key;
            final String value;
            try {
                // URLDecoder treats '+' as space; acceptable for this API as per requirements.
                key = URLDecoder.decode(rawKey, StandardCharsets.UTF_8);
                value = URLDecoder.decode(rawValue, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException e) {
                throw invalidQuery();
            }

            if (!wantedKey.equals(key)) {
                continue; // ignore unknown keys
            }

            if (found != null) {
                throw invalidQuery(); // duplicate q
            }
            found = value;
        }

        return found;
    }

    private void create(HttpExchange exchange) throws IOException {
        guard.checkOrigin(exchange.getRequestHeaders().getFirst("Origin"));
        guard.checkContentType(exchange.getRequestHeaders().getFirst("Content-Type"));
        String key = guard.requireIdempotencyKey(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
        NoteRequest request = readRequest(exchange);
        CreateResult result = service.create(key, request.title(), request.description());
        Note note = result.note();
        if (result.replay()) {
            SecurityHeaders.sendJson(exchange, 200, json.toJson(note));
        } else {
            exchange.getResponseHeaders().set("Location", COLLECTION_PATH + "/" + note.id());
            SecurityHeaders.sendJson(exchange, 201, json.toJson(note));
        }
    }

    private void update(HttpExchange exchange, long id) throws IOException {
        guard.checkOrigin(exchange.getRequestHeaders().getFirst("Origin"));
        guard.checkContentType(exchange.getRequestHeaders().getFirst("Content-Type"));
        NoteRequest request = readRequest(exchange);
        Note note = service.update(id, request.title(), request.description());
        SecurityHeaders.sendJson(exchange, 200, json.toJson(note));
    }

    private void delete(HttpExchange exchange, long id) throws IOException {
        guard.checkOrigin(exchange.getRequestHeaders().getFirst("Origin"));
        service.delete(id);
        SecurityHeaders.send(exchange, 204, "application/json; charset=utf-8", new byte[0], true);
    }

    private NoteRequest readRequest(HttpExchange exchange) throws IOException {
        byte[] body = guard.readBody(exchange.getRequestBody(),
                exchange.getRequestHeaders().getFirst("Content-Length"));
        return json.parseNoteRequest(body);
    }

    /** A non-numeric or out-of-range id behaves like an unknown note (404). */
    private static long parseId(String digits) {
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            throw new NotFoundException("Not found.");
        }
    }

    private static RequestRejectedException methodNotAllowed(String allow) {
        return new RequestRejectedException(405, "METHOD_NOT_ALLOWED", "Method not allowed.", allow);
    }

    private static RequestRejectedException invalidQuery() {
        return new RequestRejectedException(400, "INVALID_QUERY", "Invalid query parameters.", null);
    }
}