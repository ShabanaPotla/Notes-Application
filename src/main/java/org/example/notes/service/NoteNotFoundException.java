package org.example.notes.service;

/** Raised when a note id does not exist (REQ-017, REQ-023). The message carries the id only, never note text. */
public class NoteNotFoundException extends RuntimeException {
    private final long id;

    public NoteNotFoundException(long id) {
        super("Note " + id + " not found");
        this.id = id;
    }

    public long getId() {
        return id;
    }
}
