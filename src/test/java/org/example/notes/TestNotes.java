package org.example.notes;

import org.example.notes.model.Note;

import java.time.Instant;

/** Test helper: builds notes with a fixed timestamp so tests never depend on the clock. */
public final class TestNotes {

    public static final Instant FIXED = Instant.parse("2026-01-01T00:00:00Z");

    private TestNotes() {
    }

    public static Note note(long id, String title, String description) {
        return new Note(id, title, description, FIXED, FIXED);
    }
}
