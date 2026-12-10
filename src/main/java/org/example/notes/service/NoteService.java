package org.example.notes.service;

import java.util.List;
import org.example.notes.model.CreateResult;
import org.example.notes.model.Note;
import org.example.notes.model.NoteInput;
import org.example.notes.model.NotFoundException;
import org.example.notes.persistence.NoteRepository;
import org.example.notes.validation.NoteValidator;

/**
 * Validates first, then persists. Nothing reaches the repository when validation fails.
 * <p>
 * ENH-001: Provides permissive, read-only search that normalizes input and falls back to {@link #list()}
 * when the query is {@code null} or blank.
 */
public class NoteService {

    private static final String NOT_FOUND_MESSAGE = "Note not found.";

    private final NoteRepository repository;
    private final NoteValidator validator;

    public NoteService(NoteRepository repository, NoteValidator validator) {
        this.repository = repository;
        this.validator = validator;
    }

    public CreateResult create(String idempotencyKey, String title, String description) {
        NoteInput input = validator.validate(title, description);
        return repository.createIdempotent(idempotencyKey, input);
    }

    public List<Note> list() {
        return repository.findAll();
    }

    /**
     * ENH-001: Permissive search (read-only).
     * <p>
     * If {@code q} is {@code null} or blank after trimming, this returns {@link #list()}.
     * Otherwise, delegates to {@code repository.search(trimmedQ)}.
     */
    public List<Note> search(String q) {
        if (q == null) {
            return list();
        }
        String trimmedQ = q.trim();
        if (trimmedQ.isEmpty()) {
            return list();
        }
        return repository.search(trimmedQ);
    }

    public Note get(long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
    }

    public Note update(long id, String title, String description) {
        NoteInput input = validator.validate(title, description);
        return repository.update(id, input).orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
    }

    public void delete(long id) {
        if (!repository.delete(id)) {
            throw new NotFoundException(NOT_FOUND_MESSAGE);
        }
    }
}