package org.example.notes.web;

/** The Idempotency-Key header is present but blank, too long or contains characters outside [A-Za-z0-9_-]. */
class InvalidIdempotencyKeyException extends RuntimeException {

    InvalidIdempotencyKeyException() {
        super("Idempotency-Key must be 1 to 64 characters from A-Z, a-z, 0-9, '_' and '-'");
    }
}
