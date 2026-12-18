package org.example.notes.web;

/** Signals that the {id} path segment is not a positive whole number (REQ-004.1, REQ-004.2). */
public class InvalidIdException extends RuntimeException {

    public InvalidIdException(String message) {
        super(message);
    }
}
