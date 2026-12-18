package org.example.notes.service;

/** The same idempotency key was already used for different note content (REQ-005). The message has no note text. */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException() {
        super("This request key was already used for different content. The earlier attempt may already have been "
                + "saved; check the list of notes.");
    }
}
