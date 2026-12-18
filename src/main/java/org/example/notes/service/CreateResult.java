package org.example.notes.service;

import org.example.notes.model.Note;

/** Outcome of a keyed create (REQ-005): the note, and whether it was newly created (true) or a replay (false). */
public record CreateResult(Note note, boolean created) {
}
