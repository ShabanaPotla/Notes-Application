package org.example.notes.web;

/** A request was refused before reaching the service (wrong host, origin, media type, size, method, key). */
public class RequestRejectedException extends RuntimeException {
    private final int status;
    private final String code;
    private final String allow;

    public RequestRejectedException(int status, String code, String message) {
        this(status, code, message, null);
    }

    public RequestRejectedException(int status, String code, String message, String allow) {
        super(message);
        this.status = status;
        this.code = code;
        this.allow = allow;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    /** Value for the {@code Allow} header (405 only), otherwise null. */
    public String allow() {
        return allow;
    }
}
