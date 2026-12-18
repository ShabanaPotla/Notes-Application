package org.example.notes.persistence;

import org.example.notes.model.Note;

/**
 * Result of {@link NoteRepository#insertIdempotent} (REQ-005): the note, whether this call created it, and the
 * fingerprint stored with the key (the caller compares it with the fingerprint of the current request).
 */
public record IdempotentInsert(Note note, boolean created, String fingerprint) {
}
