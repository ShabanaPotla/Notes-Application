package org.example.notes.web;

import jakarta.validation.constraints.Size;
import org.example.notes.validation.NonBlankText;

/**
 * Request body for create and update (REQ-001, REQ-013, REQ-024..REQ-027, Q-004). Length counts UTF-16 code units;
 * values are stored untrimmed (Q-011). Each message names its field (REQ-026).
 */
public record NoteRequest(
        @NonBlankText(message = "title must not be blank")
        @Size(max = 100, message = "title must be at most 100 characters")
        String title,
        @NonBlankText(message = "description must not be blank")
        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description) {
}
