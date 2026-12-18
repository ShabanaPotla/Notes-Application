package org.example.notes.web;

/** The Idempotency-Key header is missing, empty or not 1 to 64 characters from [A-Za-z0-9_-] (REQ-005, D-4). */
class InvalidIdempotencyKeyException extends RuntimeException {

    InvalidIdempotencyKeyException() {
        super("Idempotency-Key header is required and must match [A-Za-z0-9_-]{1,64}");
    }
}
