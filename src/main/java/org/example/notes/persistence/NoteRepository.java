package org.example.notes.persistence;

import org.example.notes.model.Note;
import org.example.notes.model.NoteSummary;

import java.util.List;
import java.util.Optional;

/**
 * Storage operations for notes (REQ-002, REQ-005, REQ-006, REQ-007, REQ-014, REQ-020). Not-found is reported by the
 * boolean and Optional results, not by exceptions. There is no unkeyed insert: every create carries a key (D-4).
 */
public interface NoteRepository {

    /**
     * Stores a note together with its idempotency key atomically. When the key is already known the existing note and
     * the stored fingerprint are returned with created=false and nothing new is stored.
     */
    IdempotentInsert insertIdempotent(String key, String fingerprint, String title, String description);

    /** Id and title of all notes, newest first (highest id first). Empty list when there are none. */
    List<NoteSummary> findAllSummaries();

    Optional<Note> findById(long id);

    /** Replaces title and description in one statement; returns false when no note has this id. */
    boolean update(long id, String title, String description);

    /** Deletes the note and, by cascade, its key row; returns false when no note has this id. */
    boolean delete(long id);
}
