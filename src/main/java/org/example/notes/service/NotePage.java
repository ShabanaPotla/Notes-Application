package org.example.notes.service;

import org.example.notes.model.Note;

import java.util.List;

/** One page of notes plus the total number of notes that matched the query. */
public record NotePage(List<Note> items, long total) {
}
