package org.example.notes;

import org.example.notes.model.Note;
import org.example.notes.model.NoteSummary;
import org.example.notes.service.CreateResult;
import org.example.notes.service.IdempotencyConflictException;
import org.example.notes.service.NoteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * REQ-002 (notes survive a restart), Q-006, RB-Q5 (compatibility with an existing notes-v2 schema and rows), REQ-005
 * (keys live in the database). Uses a file database in a temporary directory, never ./data (D-19, C-4).
 */
class PersistenceRestartTest {

    // The DDL of the existing ./data/notes-v2 schema, as written by the previous application version.
    private static final String EXISTING_NOTE_DDL = """
            CREATE TABLE IF NOT EXISTS note (
                id          BIGINT AUTO_INCREMENT PRIMARY KEY,
                title       VARCHAR(100)  NOT NULL,
                description VARCHAR(1000) NOT NULL,
                CONSTRAINT note_title_not_blank CHECK (LENGTH(TRIM(title)) > 0),
                CONSTRAINT note_description_not_blank CHECK (LENGTH(TRIM(description)) > 0)
            )""";
    private static final String EXISTING_REQUEST_DDL = """
            CREATE TABLE IF NOT EXISTS create_request (
                request_key         VARCHAR(64) PRIMARY KEY,
                note_id             BIGINT      NOT NULL,
                request_fingerprint CHAR(64)    NOT NULL,
                created_at          TIMESTAMP   NOT NULL,
                FOREIGN KEY (note_id) REFERENCES note(id) ON DELETE CASCADE
            )""";

    @TempDir
    Path tempDir;

    private String url() {
        return "jdbc:h2:file:" + tempDir.resolve("notes").toAbsolutePath().toString().replace('\\', '/');
    }

    private ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(NotesApplication.class)
                .web(WebApplicationType.SERVLET)
                .run("--spring.datasource.url=" + url(), "--server.port=0", "--spring.main.banner-mode=off");
    }

    private static NoteSummary summary(Note note) {
        return new NoteSummary(note.id(), note.title());
    }

    @Test
    @DisplayName("REQ-002 Q-006: a note created before a restart is read back identically after the restart")
    void noteCreatedBeforeRestartIsReadBackIdenticallyAfterRestart() {
        Note created;
        try (ConfigurableApplicationContext first = start()) {
            created = first.getBean(NoteService.class).create("restart-key-1", "  Kept title ", "Kept\ndescription")
                    .note();
        }

        try (ConfigurableApplicationContext second = start()) {
            NoteService service = second.getBean(NoteService.class);
            assertThat(service.get(created.id())).isEqualTo(created);
            assertThat(service.list()).containsExactly(summary(created));
        }
    }

    @Test
    @DisplayName("REQ-002 RB-Q5: starting again on the same file runs the schema script harmlessly")
    void startingAgainOnTheSameFileRunsTheSchemaScriptHarmlessly() {
        Note created;
        try (ConfigurableApplicationContext first = start()) {
            created = first.getBean(NoteService.class).create("k1", "t", "d").note();
        }
        try (ConfigurableApplicationContext second = start()) {
            second.getBean(NoteService.class).create("k2", "t2", "d2");
        }
        try (ConfigurableApplicationContext third = start()) {
            assertThat(third.getBean(NoteService.class).list()).hasSize(2).contains(summary(created));
        }
    }

    @Test
    @DisplayName("REQ-005: a replay of a keyed create after a restart returns the original note without a duplicate")
    void replayOfAKeyedCreateAfterRestartReturnsTheOriginalNoteWithoutADuplicate() {
        CreateResult original;
        try (ConfigurableApplicationContext first = start()) {
            original = first.getBean(NoteService.class).create("restart-key", "Keyed", "text");
            assertThat(original.created()).isTrue();
        }

        try (ConfigurableApplicationContext second = start()) {
            NoteService service = second.getBean(NoteService.class);

            CreateResult replay = service.create("restart-key", "Keyed", "text");

            assertThat(replay.created()).isFalse();
            assertThat(replay.note()).isEqualTo(original.note());
            assertThat(service.list()).containsExactly(summary(original.note()));
        }
    }

    @Test
    @DisplayName("REQ-020: a deleted note stays deleted after a restart")
    void deletedNoteStaysDeletedAfterRestart() {
        try (ConfigurableApplicationContext first = start()) {
            NoteService service = first.getBean(NoteService.class);
            long id = service.create("k1", "gone", "x").note().id();
            service.delete(id);
        }
        try (ConfigurableApplicationContext second = start()) {
            assertThat(second.getBean(NoteService.class).list()).isEmpty();
        }
    }

    @Test
    @DisplayName("RB-Q5 REQ-002: the rebuilt app starts on a database pre-created with the existing schema and rows")
    void rebuiltAppStartsOnADatabaseWithTheExistingSchemaAndRows() throws SQLException {
        preCreateExistingDatabase();

        try (ConfigurableApplicationContext app = start()) {
            NoteService service = app.getBean(NoteService.class);

            // Existing rows are listed, newest first, and readable in full.
            assertThat(service.list()).containsExactly(new NoteSummary(2, "Existing two"),
                    new NoteSummary(1, "Existing one"));
            assertThat(service.get(1)).isEqualTo(new Note(1, "Existing one", "first existing description"));
            assertThat(service.get(2)).isEqualTo(new Note(2, "Existing two", "second\nexisting description"));

            // New notes are added next to the existing ones; existing notes can be updated and deleted.
            Note added = service.create("fresh-key", "Added", "new").note();
            assertThat(added.id()).isGreaterThan(2);
            assertThat(service.update(1, "Existing one edited", "changed").title()).isEqualTo("Existing one edited");
            service.delete(2);
            assertThat(service.list()).containsExactly(summary(added), new NoteSummary(1, "Existing one edited"));
        }
    }

    @Test
    @DisplayName("REQ-005 R-12: a key row written by the previous version (old fingerprint encoding) gives a conflict")
    void keyRowFromThePreviousVersionIsAConflictNotAReplay() throws SQLException {
        preCreateExistingDatabase();

        try (ConfigurableApplicationContext app = start()) {
            NoteService service = app.getBean(NoteService.class);

            assertThatThrownBy(() -> service.create("old-app-key", "Existing one", "first existing description"))
                    .isInstanceOf(IdempotencyConflictException.class);
            assertThat(service.list()).hasSize(2);
            // A fresh key always creates a new note, even with the same content (Q-003).
            assertThat(service.create("new-key", "Existing one", "first existing description").created()).isTrue();
        }
    }

    private void preCreateExistingDatabase() throws SQLException {
        try (Connection connection = DriverManager.getConnection(url());
             Statement statement = connection.createStatement()) {
            statement.execute(EXISTING_NOTE_DDL);
            statement.execute(EXISTING_REQUEST_DDL);
            statement.execute("INSERT INTO note (title, description) VALUES ('Existing one', "
                    + "'first existing description')");
            statement.execute("INSERT INTO note (title, description) VALUES ('Existing two', "
                    + "'second' || CHAR(10) || 'existing description')");
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO create_request (request_key, note_id, request_fingerprint, created_at) "
                            + "VALUES (?, ?, ?, ?)")) {
                insert.setString(1, "old-app-key");
                insert.setLong(2, 1);
                insert.setString(3, "0".repeat(64));
                insert.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC)));
                insert.executeUpdate();
            }
        }
    }
}
