package org.example.notes.persistence;

import org.example.notes.model.Note;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** {@link NoteRepository} on {@link JdbcClient}. Parameterised SQL only. */
@Repository
public class JdbcNoteRepository implements NoteRepository {

    /** Idempotency keys older than this are purged when a new key is stored. */
    static final Duration KEY_RETENTION = Duration.ofHours(24);

    private final JdbcClient jdbc;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public JdbcNoteRepository(JdbcClient jdbc, PlatformTransactionManager transactionManager, Clock clock) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Override
    public IdempotentInsert insertIdempotent(String key, String fingerprint, String title, String description) {
        // Two attempts: the second only runs when the winning row vanished (deleted) between the failed insert and
        // the re-read.
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                // Transaction 1: purge, note and key row together. A duplicate key rolls back the whole transaction.
                return transactions.execute(status -> {
                    purgeExpiredKeys();
                    Note note = insert(title, description);
                    jdbc.sql("INSERT INTO create_request (request_key, note_id, request_fingerprint, created_at) "
                                    + "VALUES (:key, :noteId, :fingerprint, :createdAt)")
                            .param("key", key)
                            .param("noteId", note.id())
                            .param("fingerprint", fingerprint)
                            .param("createdAt", LocalDateTime.now(clock))
                            .update();
                    return new IdempotentInsert(note, true, fingerprint);
                });
            } catch (DuplicateKeyException duplicate) {
                // Caught outside execute(): the failed transaction has already rolled back. Transaction 2 re-reads.
                IdempotentInsert existing = transactions.execute(status -> findByKey(key).orElse(null));
                if (existing != null) {
                    return existing;
                }
            }
        }
        throw new IllegalStateException("Idempotency key could neither be stored nor found");
    }

    private void purgeExpiredKeys() {
        jdbc.sql("DELETE FROM create_request WHERE created_at < :cutoff")
                .param("cutoff", LocalDateTime.now(clock).minus(KEY_RETENTION))
                .update();
    }

    private Optional<IdempotentInsert> findByKey(String key) {
        return jdbc.sql("SELECT n.id, n.title, n.description, r.request_fingerprint "
                        + "FROM create_request r JOIN note n ON n.id = r.note_id WHERE r.request_key = :key")
                .param("key", key)
                .query((rs, rowNum) -> new IdempotentInsert(
                        new Note(rs.getLong("id"), rs.getString("title"), rs.getString("description")),
                        false, rs.getString("request_fingerprint")))
                .optional();
    }

    @Override
    public Note insert(String title, String description) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO note (title, description) VALUES (:title, :description)")
                .param("title", title)
                .param("description", description)
                .update(keys, "id");
        Number id = keys.getKey();
        if (id == null) {
            throw new IllegalStateException("Insert did not return a generated id");
        }
        return new Note(id.longValue(), title, description);
    }

    @Override
    public List<Note> findAll() {
        return jdbc.sql("SELECT id, title, description FROM note ORDER BY id DESC")
                .query(Note.class)
                .list();
    }

    @Override
    public Optional<Note> findById(long id) {
        return jdbc.sql("SELECT id, title, description FROM note WHERE id = :id")
                .param("id", id)
                .query(Note.class)
                .optional();
    }

    @Override
    public boolean update(long id, String title, String description) {
        int rows = jdbc.sql("UPDATE note SET title = :title, description = :description WHERE id = :id")
                .param("title", title)
                .param("description", description)
                .param("id", id)
                .update();
        return rows > 0;
    }

    @Override
    public boolean delete(long id) {
        return jdbc.sql("DELETE FROM note WHERE id = :id").param("id", id).update() > 0;
    }
}
