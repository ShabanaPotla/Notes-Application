package org.example.notes.model;

/** A note: identifier, title and description only (BR-008). */
public record Note(long id, String title, String description) {
}
