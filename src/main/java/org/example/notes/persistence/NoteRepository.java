package org.example.notes.persistence;

import org.example.notes.model.Note;

import java.util.List;
import java.util.Optional;

/** Storage operations for notes. Not-found is reported by the boolean and Optional results, not by exceptions. */
public interface NoteRepository {

    /** Stores a new note and returns it with its generated id. */
    Note insert(String title, String description);

    /** All notes, newest first (highest id first). Empty list when there are none. */
    List<Note> findAll();

    Optional<Note> findById(long id);

    /** Replaces title and description; returns false when no note has this id. */
    boolean update(long id, String title, String description);

    /** Deletes the note; returns false when no note has this id. */
    boolean delete(long id);
}
