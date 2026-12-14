package org.example.notes.model;

import java.time.Instant;

/**
 * A note: identifier, title, description and the two timestamps (REQ-002). BR-008 originally limited a note to
 * id, title and description; it is relaxed only to add createdAt and updatedAt, which the server alone sets.
 */
public record Note(long id, String title, String description, Instant createdAt, Instant updatedAt) {
}
