package org.example.notes.service;

import org.example.notes.model.Note;
import org.example.notes.persistence.IdempotentInsert;
import org.example.notes.persistence.NoteRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** In-memory {@link NoteRepository} for unit tests. Can be told to fail to test error propagation. */
class FakeNoteRepository implements NoteRepository {

    private final Map<Long, Note> notes = new TreeMap<>();
    private long nextId = 1;
    private RuntimeException failure;

    void failWith(RuntimeException failure) {
        this.failure = failure;
    }

    private void checkFailure() {
        if (failure != null) {
            throw failure;
        }
    }

    @Override
    public Note insert(String title, String description) {
        checkFailure();
        Note note = new Note(nextId++, title, description);
        notes.put(note.id(), note);
        return note;
    }

    private final Map<String, Long> keyToNoteId = new java.util.HashMap<>();
    private final Map<String, String> keyToFingerprint = new java.util.HashMap<>();

    @Override
    public IdempotentInsert insertIdempotent(String key, String fingerprint, String title, String description) {
        checkFailure();
        Long existingId = keyToNoteId.get(key);
        if (existingId != null && notes.containsKey(existingId)) {
            return new IdempotentInsert(notes.get(existingId), false, keyToFingerprint.get(key));
        }
        Note note = insert(title, description);
        keyToNoteId.put(key, note.id());
        keyToFingerprint.put(key, fingerprint);
        return new IdempotentInsert(note, true, fingerprint);
    }

    @Override
    public List<Note> findAll() {
        checkFailure();
        List<Note> all = new ArrayList<>(notes.values());
        java.util.Collections.reverse(all);
        return all;
    }

    @Override
    public Optional<Note> findById(long id) {
        checkFailure();
        return Optional.ofNullable(notes.get(id));
    }

    @Override
    public boolean update(long id, String title, String description) {
        checkFailure();
        if (!notes.containsKey(id)) {
            return false;
        }
        notes.put(id, new Note(id, title, description));
        return true;
    }

    @Override
    public boolean delete(long id) {
        checkFailure();
        return notes.remove(id) != null;
    }
}
