package org.example.notes.model;

/** The idempotency key was already used with different content. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
