package org.example.notes.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.notes.model.CreateResult;
import org.example.notes.model.Note;
import org.example.notes.model.NoteInput;
import org.example.notes.persistence.NoteRepository;

/** Hand-written in-memory repository that counts calls. */
class FakeNoteRepository implements NoteRepository {

    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

    final Map<Long, Note> notes = new LinkedHashMap<>();
    final Map<String, Note> keys = new LinkedHashMap<>();

    // Legacy counter kept for backward-compatible tests.
    int calls;

    // New counters/telemetry for search-related tests.
    int findAllCalls;
    int searchCalls;
    String lastSearchQuery;

    private long nextId = 1;

    @Override
    public List<Note> findAll() {
        calls++;
        findAllCalls++;
        List<Note> all = new ArrayList<>(notes.values());
        all.sort(Comparator.comparingLong(Note::id).reversed());
        return all;
    }

    @Override
    public Optional<Note> findById(long id) {
        calls++;
        return Optional.ofNullable(notes.get(id));
    }

    @Override
    public List<Note> search(String query) {
        calls++;
        searchCalls++;
        lastSearchQuery = query;

        String q = query == null ? "" : query.trim().toLowerCase();
        if (q.isEmpty()) {
            // Keep ordering consistent with findAll (newest first).
            List<Note> all = new ArrayList<>(notes.values());
            all.sort(Comparator.comparingLong(Note::id).reversed());
            return all;
        }

        List<Note> matches = new ArrayList<>();
        for (Note note : notes.values()) {
            String title = note.title() == null ? "" : note.title();
            String description = note.description() == null ? "" : note.description();
            if (title.toLowerCase().contains(q) || description.toLowerCase().contains(q)) {
                matches.add(note);
            }
        }

        // Newest first: Fake uses monotonically increasing IDs; sort by id desc.
        matches.sort(Comparator.comparingLong(Note::id).reversed());
        return matches;
    }

    @Override
    public Note create(NoteInput input) {
        calls++;
        Note note = new Note(nextId++, input.title(), input.description(), NOW, NOW);
        notes.put(note.id(), note);
        return note;
    }

    @Override
    public CreateResult createIdempotent(String key, NoteInput input) {
        calls++;
        Note existing = keys.get(key);
        if (existing != null) {
            return new CreateResult(existing, true);
        }
        Note note = new Note(nextId++, input.title(), input.description(), NOW, NOW);
        notes.put(note.id(), note);
        keys.put(key, note);
        return new CreateResult(note, false);
    }

    @Override
    public Optional<Note> update(long id, NoteInput input) {
        calls++;
        Note old = notes.get(id);
        if (old == null) {
            return Optional.empty();
        }
        Note updated = new Note(id, input.title(), input.description(), old.createdAt(), NOW.plusSeconds(1));
        notes.put(id, updated);
        return Optional.of(updated);
    }

    @Override
    public boolean delete(long id) {
        calls++;
        return notes.remove(id) != null;
    }
}
