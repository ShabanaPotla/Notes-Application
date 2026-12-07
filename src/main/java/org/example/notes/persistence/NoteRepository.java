package org.example.notes.persistence;

import java.util.List;
import java.util.Optional;
import org.example.notes.model.ConflictException;
import org.example.notes.model.CreateResult;
import org.example.notes.model.Note;
import org.example.notes.model.NoteInput;
import org.example.notes.model.ServiceBusyException;

/** Storage of notes. Input is already validated and trimmed. */
public interface NoteRepository {

    /** All notes, newest first. */
    List<Note> findAll();

    /** Notes whose title or description contains the query (case-insensitive), newest first. */
    List<Note> search(String query);

    Optional<Note> findById(long id);

    /** Plain create without an idempotency key. */
    Note create(NoteInput input);

    /**
     * Create guarded by an idempotency key.
     *
     * @return the created note, or the stored note flagged as replay when the same key and payload
     *         were already used
     * @throws ConflictException    same key, different payload
     * @throws ServiceBusyException database lock timeout after one retry
     */
    CreateResult createIdempotent(String key, NoteInput input);

    /** @return the updated note, or empty when the id does not exist (nothing changed) */
    Optional<Note> update(long id, NoteInput input);

    /** @return false when the id does not exist */
    boolean delete(long id);

    /** Search notes by literal substring match on title or description, case-insensitive, newest first. */
    List<Note> search(String query);

    /** Search notes by literal substring match on title or description, case-insensitive, newest first. */
    List<Note> searchEnh003(String query);

    /**
     * ENH-003: Search notes by literal substring match on title or description, case-insensitive,
     * newest first. Input is already validated/trimmed by the service/handler.
     */
    List<Note> searchEnh003(String query);
}