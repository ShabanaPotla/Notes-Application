package org.example.notes.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.example.notes.model.ConflictException;
import org.example.notes.model.CreateResult;
import org.example.notes.model.Note;
import org.example.notes.model.NoteInput;
import org.example.notes.model.ServiceBusyException;

/** H2/JDBC implementation. Uses prepared statements only and one connection per operation. */
public class JdbcNoteRepository implements NoteRepository {

    private static final String SELECT_NOTE = "SELECT id, title, description, created_at, updated_at FROM note";
    private static final String UNIQUE_VIOLATION = "23505";
    private static final int LOCK_TIMEOUT_ERROR_CODE = 50200;
    private static final String LOCK_TIMEOUT_SQL_STATE = "HYT00";
    private static final int MAX_ATTEMPTS = 2;

    private final Database database;
    private final Clock clock;

    public JdbcNoteRepository(Database database, Clock clock) {
        this.database = database;
        this.clock = clock;
    }

    @Override
    public List<Note> findAll() {
        try (Connection connection = database.connection();
                PreparedStatement statement =
                        connection.prepareStatement(SELECT_NOTE + " ORDER BY created_at DESC, id DESC");
                ResultSet rows = statement.executeQuery()) {
            List<Note> notes = new ArrayList<>();
            while (rows.next()) {
                notes.add(readNote(rows));
            }
            return notes;
        } catch (SQLException e) {
            throw new PersistenceException("Could not list notes.", e);
        }
    }

    @Override
    public Optional<Note> findById(long id) {
        try (Connection connection = database.connection()) {
            return findById(connection, id);
        } catch (SQLException e) {
            throw new PersistenceException("Could not read the note.", e);
        }
    }

    @Override
    public Note create(NoteInput input) {
        try (Connection connection = database.connection()) {
            return insertNote(connection, input);
        } catch (SQLException e) {
            throw new PersistenceException("Could not create the note.", e);
        }
    }

    @Override
    public CreateResult createIdempotent(String key, NoteInput input) {
        String hash = PayloadHash.of(input);
        SQLException lockTimeout = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            try {
                return new CreateResult(insertWithKey(key, hash, input), false);
            } catch (SQLException e) {
                if (UNIQUE_VIOLATION.equals(e.getSQLState())) {
                    Optional<StoredKey> stored = lookupKey(key);
                    if (stored.isPresent()) {
                        if (stored.get().payloadHash().equals(hash)) {
                            return new CreateResult(stored.get().note(), true);
                        }
                        throw new ConflictException("Idempotency key was already used with different content.");
                    }
                    // The note was deleted between the conflict and the lookup: create again.
                } else if (isLockTimeout(e)) {
                    lockTimeout = e;
                } else {
                    throw new PersistenceException("Could not create the note.", e);
                }
            }
        }
        throw new ServiceBusyException("The server is busy, please try again.", lockTimeout);
    }

    @Override
    public Optional<Note> update(long id, NoteInput input) {
        try (Connection connection = database.connection()) {
            Instant now = now();
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE note SET title = ?, description = ?, updated_at = ? WHERE id = ?")) {
                statement.setString(1, input.title());
                statement.setString(2, input.description());
                statement.setObject(3, utc(now));
                statement.setLong(4, id);
                if (statement.executeUpdate() == 0) {
                    return Optional.empty();
                }
            }
            return findById(connection, id);
        } catch (SQLException e) {
            throw new PersistenceException("Could not update the note.", e);
        }
    }

    @Override
    public boolean delete(long id) {
        try (Connection connection = database.connection();
                PreparedStatement statement = connection.prepareStatement("DELETE FROM note WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("Could not delete the note.", e);
        }
    }

    @Override
    public List<Note> search(String query) {
        String pattern = toLikePattern(query);
        try (Connection connection = database.connection();
                PreparedStatement statement = connection.prepareStatement(
                        SELECT_NOTE
                                + " WHERE LOWER(title) LIKE ? ESCAPE '\\' OR LOWER(description) LIKE ? ESCAPE '\\'"
                                + " ORDER BY created_at DESC, id DESC")) {
            statement.setString(1, pattern);
            statement.setString(2, pattern);
            try (ResultSet rows = statement.executeQuery()) {
                List<Note> notes = new ArrayList<>();
                while (rows.next()) {
                    notes.add(readNote(rows));
                }
                return notes;
            }
        } catch (SQLException e) {
            throw new PersistenceException("Could not search notes.", e);
        }
    }

    private Note insertWithKey(String key, String hash, NoteInput input) throws SQLException {
        try (Connection connection = database.connection()) {
            connection.setAutoCommit(false);
            try {
                Note note = insertNote(connection, input);
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO idempotency_key (key_value, payload_hash, note_id, created_at) "
                                + "VALUES (?, ?, ?, ?)")) {
                    statement.setString(1, key);
                    statement.setString(2, hash);
                    statement.setLong(3, note.id());
                    statement.setObject(4, utc(note.createdAt()));
                    statement.executeUpdate();
                }
                connection.commit();
                return note;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection);
                throw e;
            }
        }
    }

    private Optional<StoredKey> lookupKey(String key) {
        try (Connection connection = database.connection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT k.payload_hash, n.id, n.title, n.description, n.created_at, n.updated_at "
                                + "FROM idempotency_key k JOIN note n ON n.id = k.note_id WHERE k.key_value = ?")) {
            statement.setString(1, key);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                Note note = new Note(
                        rows.getLong("id"),
                        rows.getString("title"),
                        rows.getString("description"),
                        instant(rows, "created_at"),
                        instant(rows, "updated_at"));
                return Optional.of(new StoredKey(rows.getString("payload_hash"), note));
            }
        } catch (SQLException e) {
            throw new PersistenceException("Could not look up the idempotency key.", e);
        }
    }

    private Note insertNote(Connection connection, NoteInput input) throws SQLException {
        Instant now = now();
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO note (title, description, created_at, updated_at) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, input.title());
            statement.setString(2, input.description());
            statement.setObject(3, utc(now));
            statement.setObject(4, utc(now));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No generated id returned.");
                }
                return new Note(keys.getLong(1), input.title(), input.description(), now, now);
            }
        }
    }

    private static Optional<Note> findById(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_NOTE + " WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readNote(rows)) : Optional.empty();
            }
        }
    }

    private static Note readNote(ResultSet rows) throws SQLException {
        return new Note(
                rows.getLong("id"),
                rows.getString("title"),
                rows.getString("description"),
                instant(rows, "created_at"),
                instant(rows, "updated_at"));
    }

    private static Instant instant(ResultSet rows, String column) throws SQLException {
        return rows.getObject(column, OffsetDateTime.class).toInstant();
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static boolean isLockTimeout(SQLException e) {
        return e.getErrorCode() == LOCK_TIMEOUT_ERROR_CODE || LOCK_TIMEOUT_SQL_STATE.equals(e.getSQLState());
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // The connection is closed right after; nothing more to do.
        }
    }

    /**
     * Escapes LIKE metacharacters using backslash so the input is treated as a literal substring
     * when used with {@code LIKE ... ESCAPE '\'}.
     */
    private static String escapeLikeLiteral(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' || c == '%' || c == '_') {
                out.append('\\');
            }
            out.append(c);
        }
        return out.toString();
    }

    private static String toLikePattern(String query) {
        return "%" + escapeLikeLiteral(query.toLowerCase()) + "%";
    }

    private record StoredKey(String payloadHash, Note note) {
    }
}