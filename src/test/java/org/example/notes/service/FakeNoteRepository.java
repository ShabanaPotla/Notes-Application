package org.example.notes.service;

import org.example.notes.model.Note;
import org.example.notes.persistence.NoteRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** In-memory {@link NoteRepository} for unit tests. Can be told to fail to test error propagation. */
class FakeNoteRepository implements NoteRepository {

    private static final Instant BASE = Instant.parse("2026-01-01T00:00:00Z");

    private final Map<Long, Note> notes = new TreeMap<>();
    private long nextId = 1;
    private long tick = 0;
    private RuntimeException failure;

    void failWith(RuntimeException failure) {
        this.failure = failure;
    }

    private void checkFailure() {
        if (failure != null) {
            throw failure;
        }
    }

    /** Deterministic clock: every write moves time forward by one second. */
    private Instant now() {
        return BASE.plusSeconds(tick++);
    }

    @Override
    public Note insert(String title, String description) {
        checkFailure();
        Instant now = now();
        Note note = new Note(nextId++, title, description, now, now);
        notes.put(note.id(), note);
        return note;
    }

    @Override
    public List<Note> findAll() {
        checkFailure();
        List<Note> all = new ArrayList<>(notes.values());
        java.util.Collections.reverse(all);
        return all;
    }

    private List<Note> matching(String query) {
        List<Note> all = findAll();
        if (query == null) {
            return all;
        }
        String q = query.toLowerCase(Locale.ROOT);
        return all.stream()
                .filter(n -> n.title().toLowerCase(Locale.ROOT).contains(q)
                        || n.description().toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    @Override
    public List<Note> search(String query, int limit, int offset) {
        List<Note> matches = matching(query);
        if (offset >= matches.size()) {
            return List.of();
        }
        return matches.subList(offset, (int) Math.min((long) matches.size(), (long) offset + limit));
    }

    @Override
    public long count(String query) {
        return matching(query).size();
    }

    @Override
    public Optional<Note> findById(long id) {
        checkFailure();
        return Optional.ofNullable(notes.get(id));
    }

    @Override
    public boolean update(long id, String title, String description) {
        checkFailure();
        Note existing = notes.get(id);
        if (existing == null) {
            return false;
        }
        notes.put(id, new Note(id, title, description, existing.createdAt(), now()));
        return true;
    }

    @Override
    public boolean delete(long id) {
        checkFailure();
        return notes.remove(id) != null;
    }
}
