package org.example.notes.service;

import java.util.List;
import org.example.notes.model.CreateResult;
import org.example.notes.model.Note;
import org.example.notes.model.NoteInput;
import org.example.notes.model.NotFoundException;
import org.example.notes.persistence.NoteRepository;
import org.example.notes.validation.NoteValidator;

/** Validates first, then persists. Nothing reaches the repository when validation fails. */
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
     * Treats {@code q} as already validated/trimmed by the web layer; still defensively handles null.
     * Calls {@link NoteRepository#search(String)} when {@code q} is non-blank, else {@link NoteRepository#findAll()}.
     */
    public List<Note> search(String q) {
        if (q == null) {
            return repository.findAll();
        }
        return q.isBlank() ? repository.findAll() : repository.search(q);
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