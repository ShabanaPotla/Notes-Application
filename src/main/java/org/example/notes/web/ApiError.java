package org.example.notes.web;

import java.util.List;

/** The single JSON shape for every error response (REQ-026, REQ-031). {@code fieldErrors} is empty when n/a. */
public record ApiError(int status, String error, String message, List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
