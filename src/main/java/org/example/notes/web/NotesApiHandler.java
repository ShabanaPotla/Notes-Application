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
                case "GET" -> listOrSearch(exchange);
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

    private void listOrSearch(HttpExchange exchange) throws IOException {
        String rawQuery = exchange.getRequestURI().getRawQuery();
        if (rawQuery == null || rawQuery.isEmpty()) {
            SecurityHeaders.sendJson(exchange, 200, json.toJson(service.list()));
            return;
        }

        String q = parseQOrThrow(rawQuery);
        if (q == null || q.isBlank()) {
            SecurityHeaders.sendJson(exchange, 200, json.toJson(service.list()));
            return;
        }

        SecurityHeaders.sendJson(exchange, 200, json.toJson(service.search(q)));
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

    /**
     * Parses the raw query string and returns decoded {@code q} if present, or {@code null} if not present.
     *
     * <p>Rules (strict but practical):
     * <ul>
     *   <li>Accept {@code application/x-www-form-urlencoded} pairs separated by {@code &}.</li>
     *   <li>Only parameter name {@code q} is recognized.</li>
     *   <li>Multiple {@code q} parameters are rejected.</li>
     *   <li>Any parameter with no {@code =} is rejected (e.g. {@code q} or {@code x}).</li>
     *   <li>Percent-decoding uses UTF-8.</li>
     * </ul>
     */
    private static String parseQOrThrow(String rawQuery) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return null;
        }

        try {
            String q = null;
            String[] parts = rawQuery.split("&", -1);
            for (String part : parts) {
                if (part.isEmpty()) {
                    // e.g. /api/notes?&&
                    throw new MalformedRequestException("Malformed query string: empty parameter.");
                }

                int eq = part.indexOf('=');
                if (eq < 0) {
                    // e.g. 'q' or 'x'
                    throw new MalformedRequestException("Malformed query string: parameters must be key=value.");
                }

                String rawKey = part.substring(0, eq);
                String rawValue = part.substring(eq + 1);

                if (rawKey.isEmpty()) {
                    // e.g. '=x'
                    throw new MalformedRequestException("Malformed query string: parameter name is missing.");
                }

                String key = URLDecoder.decode(rawKey, StandardCharsets.UTF_8);
                if ("q".equals(key)) {
                    if (q != null) {
                        throw new MalformedRequestException("Malformed query string: multiple 'q' parameters are not allowed.");
                    }
                    q = URLDecoder.decode(rawValue, StandardCharsets.UTF_8);
                }
            }
            return q;
        } catch (IllegalArgumentException e) {
            // Thrown by URLDecoder on malformed % sequences.
            throw new MalformedRequestException("Malformed query string: invalid percent-encoding.");
        }
    }

    private static RequestRejectedException methodNotAllowed(String allow) {
        return new RequestRejectedException(405, "METHOD_NOT_ALLOWED", "Method not allowed.", allow);
    }
}