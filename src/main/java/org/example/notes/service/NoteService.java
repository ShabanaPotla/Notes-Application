package org.example.notes.service;

import org.example.notes.model.Note;
import org.example.notes.persistence.NoteRepository;
import org.springframework.stereotype.Service;

import java.util.List;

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

    public List<Note> list() {
        return repository.findAll();
    }

    public Note get(long id) {
        return repository.findById(id).orElseThrow(() -> new NoteNotFoundException(id));
    }

    public Note update(long id, String title, String description) {
        if (!repository.update(id, title, description)) {
            throw new NoteNotFoundException(id);
        }
        return new Note(id, title, description);
    }

    public void delete(long id) {
        if (!repository.delete(id)) {
            throw new NoteNotFoundException(id);
        }
    }
}
