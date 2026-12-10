package org.example.notes.service;

/** Raised when a note id does not exist. */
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
