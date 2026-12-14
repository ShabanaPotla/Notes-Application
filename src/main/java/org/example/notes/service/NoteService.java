package org.example.notes.service;

import org.example.notes.model.Note;
import org.example.notes.persistence.NoteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use cases for notes. Input is assumed already validated by the web layer. */
@Service
public class NoteService {

    private final NoteRepository repository;

    public NoteService(NoteRepository repository) {
        this.repository = repository;
    }

    public Note create(String title, String description) {
        return repository.insert(title, description);
    }

    /** Lists notes, newest first. A blank query means no filter; a null limit means all; a null offset means 0. */
    @Transactional(readOnly = true)
    public NotePage list(String query, Integer limit, Integer offset) {
        String normalized = (query == null || query.isBlank()) ? null : query.trim();
        int effectiveLimit = limit == null ? Integer.MAX_VALUE : limit;
        int effectiveOffset = offset == null ? 0 : offset;
        return new NotePage(repository.search(normalized, effectiveLimit, effectiveOffset),
                repository.count(normalized));
    }

    public Note get(long id) {
        return repository.findById(id).orElseThrow(() -> new NoteNotFoundException(id));
    }

    @Transactional
    public Note update(long id, String title, String description) {
        if (!repository.update(id, title, description)) {
            throw new NoteNotFoundException(id);
        }
        return repository.findById(id).orElseThrow(() -> new NoteNotFoundException(id));
    }

    public void delete(long id) {
        if (!repository.delete(id)) {
            throw new NoteNotFoundException(id);
        }
    }
}
