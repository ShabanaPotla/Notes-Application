package org.example.notes.service;

import org.example.notes.model.Note;
import org.example.notes.model.NoteSummary;
import org.example.notes.persistence.IdempotentInsert;
import org.example.notes.persistence.NoteRepository;
import org.springframework.stereotype.Service;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Use cases for notes (REQ-002, REQ-005, REQ-006, REQ-008, REQ-014, REQ-017, REQ-020, REQ-023). Input is assumed
 * already validated by the web layer. Exception messages carry ids only, never note text.
 */
@Service
public class NoteService {

    /** Version byte of the fingerprint encoding (D-17). */
    private static final byte FINGERPRINT_VERSION = 0x01;

    private final NoteRepository repository;

    public NoteService(NoteRepository repository) {
        this.repository = repository;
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

    /**
     * Lowercase hex SHA-256 over an unambiguous encoding (D-17): a version byte, then for title and description the
     * length in UTF-16 code units as a 4-byte big-endian integer, followed by each code unit as 2 bytes big-endian.
     * Code units are hashed directly (no charset), so lone surrogates are not replaced and two different
     * (title, description) pairs never give the same input bytes.
     */
    static String fingerprint(String title, String description) {
        ByteBuffer buffer = ByteBuffer.allocate(1 + 4 + 2 * title.length() + 4 + 2 * description.length());
        buffer.put(FINGERPRINT_VERSION);
        putField(buffer, title);
        putField(buffer, description);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(buffer.array()));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static void putField(ByteBuffer buffer, String field) {
        buffer.putInt(field.length());
        for (int i = 0; i < field.length(); i++) {
            buffer.putChar(field.charAt(i));
        }
    }

    public List<NoteSummary> list() {
        return repository.findAllSummaries();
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
