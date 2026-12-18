package org.example.notes.model;

/** A note: identifier, title and description only (REQ-002, REQ-008, REQ-012, A-003). */
public record Note(long id, String title, String description) {
}
