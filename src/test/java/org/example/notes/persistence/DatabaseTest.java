package org.example.notes.persistence;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseTest {

    private Database database;

    @AfterEach
    void tearDown() {
        if (database != null) {
            database.close();
        }
    }

    private static String uniqueName() {
        return "dbtest-" + UUID.randomUUID();
    }

    private static int countTables(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
                        + "WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME IN ('NOTE', 'IDEMPOTENCY_KEY')")) {
            rows.next();
            return rows.getInt(1);
        }
    }

    @Test
    void schemaIsCreatedOnEmptyDatabase() throws SQLException {
        database = Database.inMemory(uniqueName());

        try (Connection connection = database.connection()) {
            assertEquals(2, countTables(connection));
        }
    }

    @Test
    void createSchemaTwiceIsHarmless() throws SQLException {
        database = Database.inMemory(uniqueName());

        assertDoesNotThrow(() -> database.createSchema());
        try (Connection connection = database.connection()) {
            assertEquals(2, countTables(connection));
        }
    }

    @Test
    void dataWrittenOnOneConnectionIsVisibleOnALaterConnection() throws SQLException {
        database = Database.inMemory(uniqueName());
        try (Connection first = database.connection(); Statement statement = first.createStatement()) {
            statement.execute("INSERT INTO note (title, description, created_at, updated_at) VALUES "
                    + "('t', 'd', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
        }

        try (Connection second = database.connection();
                Statement statement = second.createStatement();
                ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM note")) {
            rows.next();
            assertEquals(1, rows.getInt(1));
        }
    }

    @Test
    void closeCanBeCalledTwice() {
        database = Database.inMemory(uniqueName());

        assertDoesNotThrow(() -> database.close());
        assertDoesNotThrow(() -> database.close());
    }

    @Test
    void invalidInMemoryNameIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Database.inMemory("a;b"));
        assertThrows(IllegalArgumentException.class, () -> Database.inMemory(""));
    }

    @Test
    void relativeFilePathIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Database.file(Path.of("data", "notebook")));
    }

    @Test
    void fileDatabaseWritesToConfiguredPathOnly(@TempDir Path temp) throws IOException {
        Path base = temp.resolve("nested").resolve("notebook");
        Files.createDirectories(base.getParent());

        database = Database.file(base);
        database.close();

        try (Stream<Path> files = Files.list(base.getParent())) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().equals("notebook.mv.db")));
        }
    }
}
