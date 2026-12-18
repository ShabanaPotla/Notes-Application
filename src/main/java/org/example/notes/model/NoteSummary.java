package org.example.notes.model;

/** Title-only list entry: identifier and title (REQ-006, REQ-007, D-6). The description is shown only in the details. */
public record NoteSummary(long id, String title) {
}
