package org.example.notes.persistence;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.example.notes.config.AppConfig;

/**
 * Owns the H2 JDBC URL, the schema and the shutdown of the database. A new connection is opened for
 * every operation. {@code DB_CLOSE_DELAY=-1} keeps the database open between connections until
 * {@link #close()} runs {@code SHUTDOWN}.
 */
public final class Database implements AutoCloseable {

    private static final Pattern MEMORY_NAME = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final String url;
    private final AtomicBoolean closed = new AtomicBoolean();

    private Database(String url) {
        this.url = url;
    }

    /** File database at the given absolute path (without the {@code .mv.db} suffix). */
    public static Database file(Path absolutePath) {
        if (!absolutePath.isAbsolute()) {
            throw new IllegalArgumentException("Database path must be absolute.");
        }
        String text = absolutePath.toString().replace('\\', '/');
        if (text.indexOf(';') >= 0 || text.indexOf('"') >= 0) {
            throw new IllegalArgumentException("Database path must not contain ';' or '\"'.");
        }
        return open("jdbc:h2:file:" + text + ";DB_CLOSE_DELAY=-1");
    }

    /** In-memory database for tests; the name must be unique per test. */
    public static Database inMemory(String name) {
        return inMemory(name, null);
    }

    /**
     * In-memory database with an explicit H2 lock timeout in milliseconds, so lock tests stay short.
     *
     * @param lockTimeoutMillis timeout, or null for the H2 default
     */
    public static Database inMemory(String name, Integer lockTimeoutMillis) {
        if (name == null || !MEMORY_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid in-memory database name.");
        }
        String url = "jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1";
        if (lockTimeoutMillis != null) {
            url += ";LOCK_TIMEOUT=" + lockTimeoutMillis;
        }
        return open(url);
    }

    private static Database open(String url) {
        Database database = new Database(url);
        try {
            database.createSchema();
        } catch (SQLException e) {
            database.close();
            throw new PersistenceException("Could not open the database.", e);
        }
        return database;
    }

    /** Opens a new connection. The caller closes it. */
    public Connection connection() throws SQLException {
        return DriverManager.getConnection(url);
    }

    /** Creates the tables if missing; safe to call repeatedly. */
    public void createSchema() throws SQLException {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS note ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                    + "title VARCHAR(" + AppConfig.TITLE_COLUMN_SIZE + ") NOT NULL, "
                    + "description VARCHAR(" + AppConfig.DESCRIPTION_COLUMN_SIZE + ") NOT NULL, "
                    + "created_at TIMESTAMP(3) WITH TIME ZONE NOT NULL, "
                    + "updated_at TIMESTAMP(3) WITH TIME ZONE NOT NULL, "
                    + "CONSTRAINT note_title_not_blank CHECK (LENGTH(TRIM(title)) > 0), "
                    + "CONSTRAINT note_desc_not_blank CHECK (LENGTH(TRIM(description)) > 0))");
            statement.execute("CREATE TABLE IF NOT EXISTS idempotency_key ("
                    + "key_value VARCHAR(64) PRIMARY KEY, "
                    + "payload_hash VARCHAR(64) NOT NULL, "
                    + "note_id BIGINT NOT NULL REFERENCES note(id) ON DELETE CASCADE, "
                    + "created_at TIMESTAMP(3) WITH TIME ZONE NOT NULL)");
        }
    }

    /** Runs {@code SHUTDOWN}. Idempotent. */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute("SHUTDOWN");
        } catch (SQLException e) {
            System.getLogger(Database.class.getName())
                    .log(System.Logger.Level.WARNING, "Database shutdown reported an error: SQLState {0}",
                            e.getSQLState());
        }
    }
}
