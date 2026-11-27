package org.example.notes.persistence;

/** Unexpected database failure (mapped to 500). */
public class PersistenceException extends RuntimeException {
    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
