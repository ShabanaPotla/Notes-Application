package org.example.notes.model;

/** Outcome of an idempotent create: the note and whether it is a replay of an earlier request. */
public record CreateResult(Note note, boolean replay) {
}
