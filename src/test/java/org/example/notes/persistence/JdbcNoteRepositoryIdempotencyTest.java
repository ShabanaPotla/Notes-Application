package org.example.notes.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;
import org.example.notes.TestClock;
import org.example.notes.model.ConflictException;
import org.example.notes.model.CreateResult;
import org.example.notes.model.Note;
import org.example.notes.model.NoteInput;
import org.example.notes.model.ServiceBusyException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class JdbcNoteRepositoryIdempotencyTest {

    private Database database;
    private JdbcNoteRepository repository;

    private void open(Integer lockTimeoutMillis) {
        database = Database.inMemory("idem-" + UUID.randomUUID(), lockTimeoutMillis);
        repository = new JdbcNoteRepository(database, new TestClock());
    }

    @AfterEach
    void tearDown() {
        if (database != null) {
            database.close();
        }
    }

    private int count(String table) throws SQLException {
        try (Connection connection = database.connection();
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rows.next();
            return rows.getInt(1);
        }
    }

    @Test
    void firstCreateStoresOneNoteAndOneKey() throws SQLException {
        open(null);

        CreateResult result = repository.createIdempotent("key-1", new NoteInput("t", "d"));

        assertFalse(result.replay());
        assertEquals(1, count("note"));
        assertEquals(1, count("idempotency_key"));
        assertEquals(result.note(), repository.findById(result.note().id()).orElseThrow());
    }

    @Test
    void sameKeyAndPayloadReturnsTheSameNoteAsReplay() throws SQLException {
        open(null);
        CreateResult first = repository.createIdempotent("key-1", new NoteInput("t", "d"));

        CreateResult second = repository.createIdempotent("key-1", new NoteInput("t", "d"));

        assertTrue(second.replay());
        assertEquals(first.note().id(), second.note().id());
        assertEquals(first.note(), second.note());
        assertEquals(1, count("note"));
        assertEquals(1, count("idempotency_key"));
    }

    @Test
    void sameKeyWithDifferentPayloadIsAConflictAndStoresNothingNew() throws SQLException {
        open(null);
        repository.createIdempotent("key-1", new NoteInput("t", "d"));

        assertThrows(ConflictException.class,
                () -> repository.createIdempotent("key-1", new NoteInput("t", "different")));

        assertEquals(1, count("note"));
        assertEquals(1, count("idempotency_key"));
    }

    @Test
    void differentKeysCreateSeparateNotesEvenWithIdenticalContent() throws SQLException {
        open(null);

        CreateResult a = repository.createIdempotent("key-a", new NoteInput("t", "d"));
        CreateResult b = repository.createIdempotent("key-b", new NoteInput("t", "d"));

        assertNotEquals(a.note().id(), b.note().id());
        assertEquals(2, count("note"));
    }

    @Test
    void payloadHashUsesLengthPrefixes() {
        String one = PayloadHash.of(new NoteInput("a\nb", "c"));
        String two = PayloadHash.of(new NoteInput("a", "b\nc"));

        assertNotEquals(one, two);
        assertEquals(64, one.length());
        assertTrue(one.matches("[0-9a-f]{64}"));
        assertEquals(one, PayloadHash.of(new NoteInput("a\nb", "c")));
    }

    @Test
    void failedCreateLeavesNoOrphanNoteRow() throws SQLException {
        open(null);
        // A key longer than VARCHAR(64) makes the key insert fail after the note insert succeeded.
        String tooLongKey = "k".repeat(65);

        assertThrows(PersistenceException.class,
                () -> repository.createIdempotent(tooLongKey, new NoteInput("t", "d")));

        assertEquals(0, count("note"));
        assertEquals(0, count("idempotency_key"));
    }

    @Test
    void idGapsAreTolerated() throws SQLException {
        open(null);
        repository.createIdempotent("key-1", new NoteInput("t", "d"));
        assertThrows(PersistenceException.class,
                () -> repository.createIdempotent("k".repeat(65), new NoteInput("t", "d")));

        CreateResult next = repository.createIdempotent("key-2", new NoteInput("t2", "d2"));

        assertEquals(2, count("note"));
        assertTrue(next.note().id() >= 2);
    }

    @Test
    void deletedNoteMakesTheKeyReusableAsANewCreate() throws SQLException {
        open(null);
        CreateResult first = repository.createIdempotent("key-1", new NoteInput("t", "d"));
        repository.delete(first.note().id());

        CreateResult again = repository.createIdempotent("key-1", new NoteInput("t", "d"));

        assertFalse(again.replay());
        assertNotEquals(first.note().id(), again.note().id());
        assertEquals(1, count("note"));
    }

    @Test
    void heldLockEndsInServiceBusyAndLeavesNoRow() throws SQLException {
        open(300);
        try (Connection holder = database.connection()) {
            holder.setAutoCommit(false);
            long noteId;
            try (PreparedStatement insert = holder.prepareStatement(
                    "INSERT INTO note (title, description, created_at, updated_at) "
                            + "VALUES ('h', 'h', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                    Statement.RETURN_GENERATED_KEYS)) {
                insert.executeUpdate();
                try (ResultSet keys = insert.getGeneratedKeys()) {
                    keys.next();
                    noteId = keys.getLong(1);
                }
            }
            try (PreparedStatement key = holder.prepareStatement(
                    "INSERT INTO idempotency_key (key_value, payload_hash, note_id, created_at) "
                            + "VALUES ('held-key', 'x', ?, CURRENT_TIMESTAMP)")) {
                key.setLong(1, noteId);
                key.executeUpdate();
            }

            ServiceBusyException busy = assertThrows(ServiceBusyException.class,
                    () -> assertTimeoutBounded(() -> repository.createIdempotent("held-key", new NoteInput("t", "d"))));

            assertTrue(busy.getCause() instanceof SQLException);
            holder.rollback();
        }

        assertEquals(0, count("note"));
        assertEquals(0, count("idempotency_key"));
    }

    private static void assertTimeoutBounded(Runnable action) {
        org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(Duration.ofSeconds(20), action::run);
    }
}
