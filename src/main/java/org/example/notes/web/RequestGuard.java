package org.example.notes.web;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Request checks shared by every handler: Host (DNS rebinding), Origin on writes (cross-site
 * requests), media type, Idempotency-Key format and a bounded body read.
 */
public class RequestGuard {

    static final String FORBIDDEN = "FORBIDDEN_ORIGIN";
    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private final Set<String> allowedHosts;
    private final Set<String> allowedOrigins;
    private final int maxBodyBytes;

    /**
     * @param port         the port the server is actually bound to
     * @param maxBodyBytes request body cap in bytes
     */
    public RequestGuard(int port, int maxBodyBytes) {
        this.allowedHosts = Set.of("localhost:" + port, "127.0.0.1:" + port);
        this.allowedOrigins = Set.of("http://localhost:" + port, "http://127.0.0.1:" + port);
        this.maxBodyBytes = maxBodyBytes;
    }

    /** Exact match of the Host header against localhost or 127.0.0.1 plus the bound port. */
    public void checkHost(String hostHeader) {
        if (hostHeader == null || !allowedHosts.contains(hostHeader.toLowerCase(Locale.ROOT))) {
            throw new RequestRejectedException(403, FORBIDDEN, "Request host is not allowed.");
        }
    }

    /**
     * Origin check for POST, PUT and DELETE. An absent Origin passes (non-browser clients); a present
     * one, including {@code null}, must equal the server origin.
     */
    public void checkOrigin(String originHeader) {
        if (originHeader != null && !allowedOrigins.contains(originHeader)) {
            throw new RequestRejectedException(403, FORBIDDEN, "Request origin is not allowed.");
        }
    }

    /** Requires media type application/json; parameters such as charset are accepted. */
    public void checkContentType(String contentTypeHeader) {
        if (contentTypeHeader != null) {
            String mediaType = contentTypeHeader;
            int semicolon = mediaType.indexOf(';');
            if (semicolon >= 0) {
                mediaType = mediaType.substring(0, semicolon);
            }
            if (mediaType.strip().equalsIgnoreCase("application/json")) {
                return;
            }
        }
        throw new RequestRejectedException(415, "UNSUPPORTED_MEDIA_TYPE", "Content-Type must be application/json.");
    }

    /** @return the key, after checking it matches {@code [A-Za-z0-9-]{1,64}} */
    public String requireIdempotencyKey(String header) {
        if (header == null || !IDEMPOTENCY_KEY.matcher(header).matches()) {
            throw new RequestRejectedException(400, "MISSING_IDEMPOTENCY_KEY",
                    "A valid Idempotency-Key header is required.");
        }
        return header;
    }

    /**
     * Reads the body, never more than the cap plus one byte, so chunked bodies are bounded too.
     *
     * @throws RequestRejectedException 413 when the body is larger than the cap
     */
    public byte[] readBody(InputStream in, String contentLengthHeader) throws IOException {
        if (contentLengthHeader != null) {
            try {
                if (Long.parseLong(contentLengthHeader.strip()) > maxBodyBytes) {
                    throw tooLarge();
                }
            } catch (NumberFormatException ignored) {
                // Not a number: the actual read below still enforces the cap.
            }
        }
        byte[] body = in.readNBytes(maxBodyBytes + 1);
        if (body.length > maxBodyBytes) {
            throw tooLarge();
        }
        return body;
    }

    private static RequestRejectedException tooLarge() {
        return new RequestRejectedException(413, "PAYLOAD_TOO_LARGE", "Request body is too large.");
    }
}
