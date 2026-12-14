package org.example.notes.persistence;

import org.example.notes.model.Note;

import java.util.List;
import java.util.Optional;

/** Storage operations for notes. Not-found is reported by the boolean and Optional results, not by exceptions. */
public interface NoteRepository {

    /** Stores a new note and returns it with its generated id and timestamps. */
    Note insert(String title, String description);

    /** All notes, newest first (highest id first). Empty list when there are none. */
    List<Note> findAll();

    /**
     * Notes whose title or description contains {@code query} (case-insensitive, literal text), newest first.
     * A null query matches every note. An offset beyond the end yields an empty list.
     */
    List<Note> search(String query, int limit, int offset);

    /** Number of notes matching {@code query} (null matches every note). */
    long count(String query);

    Optional<Note> findById(long id);

    /** Replaces title and description and sets updatedAt; returns false when no note has this id. */
    boolean update(long id, String title, String description);

    /** Deletes the note; returns false when no note has this id. */
    boolean delete(long id);
}
