package org.example.notes.service;

import org.example.notes.model.Note;
import org.example.notes.persistence.IdempotentInsert;
import org.example.notes.persistence.NoteRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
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

    /**
     * Creates a note once per idempotency key (REQ-005). A repeated key with the same content returns the stored note
     * with created=false; a repeated key with different content throws {@link IdempotencyConflictException}.
     */
    public CreateResult create(String key, String title, String description) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Idempotency key must not be blank");
        }
        String fingerprint = fingerprint(title, description);
        IdempotentInsert result = repository.insertIdempotent(key, fingerprint, title, description);
        if (!result.created() && !result.fingerprint().equals(fingerprint)) {
            throw new IdempotencyConflictException();
        }
        return new CreateResult(result.note(), result.created());
    }

    /** Lowercase hex SHA-256 of title, a NUL separator and description. */
    static String fingerprint(String title, String description) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest((title + '\u0000' + description).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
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
