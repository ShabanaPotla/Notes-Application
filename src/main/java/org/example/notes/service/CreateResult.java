package org.example.notes.service;

import org.example.notes.model.Note;

/** Outcome of a keyed create: the note, and whether it was newly created (true) or a replay of an earlier request. */
public record CreateResult(Note note, boolean created) {
}
