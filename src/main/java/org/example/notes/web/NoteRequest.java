package org.example.notes.web;

/** Parsed request body. A field is null when it was absent; the validator reports it as required. */
public record NoteRequest(String title, String description) {
}
