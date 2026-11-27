package org.example.notes.model;

import java.time.Instant;

/** A stored note. Timestamps are UTC instants with millisecond precision. */
public record Note(long id, String title, String description, Instant createdAt, Instant updatedAt) {
}
