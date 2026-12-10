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

    /**
     * Search notes by a literal substring query.
     * <p>
     * Contract (ENH-001):
     * <ul>
     *   <li>{@code query} is already validated/trimmed by the service and must be non-blank.</li>
     *   <li>Matches are case-insensitive substrings in {@code title} or {@code description}.</li>
     *   <li>Results are returned newest first, consistent with {@link #findAll()}.</li>
     * </ul>
     *
     * @param query literal substring to search for (already validated/trimmed by the service)
     * @return matching notes, newest first
     */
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
}