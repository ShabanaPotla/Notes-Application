package org.example.notes.web;

/** The request body is not acceptable JSON for this API (mapped to 400 MALFORMED_REQUEST). */
public class MalformedRequestException extends RuntimeException {
    public MalformedRequestException(String message) {
        super(message);
    }

    public MalformedRequestException(String message, Throwable cause) {
        super(message, cause);
    }
}
