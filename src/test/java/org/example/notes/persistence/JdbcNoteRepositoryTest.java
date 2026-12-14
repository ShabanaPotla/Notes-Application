package org.example.notes.persistence;

import org.example.notes.model.Note;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** REQ-007, REQ-001..005 (storage), BR-002/003 (backstop), BR-008. Runs on an in-memory H2 created from schema.sql. */
@JdbcTest
@Import(JdbcNoteRepository.class)
class JdbcNoteRepositoryTest {

    @Autowired
    private NoteRepository repository;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DataSource dataSource;

    @Test
    void insertReturnsNoteWithGeneratedId() {
        Note note = repository.insert("Shopping", "Milk and eggs");

        assertThat(note.id()).isPositive();
        assertThat(note.title()).isEqualTo("Shopping");
        assertThat(note.description()).isEqualTo("Milk and eggs");
    }

    @Test
    void findAllOnEmptyTableReturnsEmptyList() {
        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    void findAllReturnsNewestFirst() {
        Note first = repository.insert("first", "a");
        Note second = repository.insert("second", "b");
        Note third = repository.insert("third", "c");

        assertThat(repository.findAll()).containsExactly(third, second, first);
    }

    @Test
    void findByIdReturnsStoredNote() {
        Note stored = repository.insert("t", "d");

        assertThat(repository.findById(stored.id())).contains(stored);
    }

    @Test
    void findByIdOfMissingNoteIsEmpty() {
        assertThat(repository.findById(987654L)).isEqualTo(Optional.empty());
    }

    @Test
    void updateReplacesBothFieldsOnly() {
        Note target = repository.insert("old", "old text");
        Note other = repository.insert("other", "other text");

        boolean updated = repository.update(target.id(), "new", "new text");

        assertThat(updated).isTrue();
        Note after = repository.findById(target.id()).orElseThrow();
        assertThat(after.title()).isEqualTo("new");
        assertThat(after.description()).isEqualTo("new text");
        assertThat(after.createdAt()).isEqualTo(target.createdAt());
        assertThat(after.updatedAt()).isAfterOrEqualTo(target.updatedAt());
        assertThat(repository.findById(other.id())).contains(other);
    }

    @Test
    void insertSetsBothTimestampsAndTheyAreEqual() {
        Note note = repository.insert("t", "d");

        assertThat(note.createdAt()).isNotNull();
        assertThat(note.updatedAt()).isEqualTo(note.createdAt());
    }

    @Test
    void searchMatchesTitleOrDescriptionCaseInsensitively() {
        Note a = repository.insert("Groceries", "milk");
        Note b = repository.insert("Work", "Send REPORT");
        repository.insert("Other", "nothing");

        assertThat(repository.search("GROC", 10, 0)).containsExactly(a);
        assertThat(repository.search("report", 10, 0)).containsExactly(b);
        assertThat(repository.count("report")).isEqualTo(1);
    }

    @Test
    void searchTreatsPercentUnderscoreAndEscapeCharacterLiterally() {
        Note percent = repository.insert("100% done", "x");
        repository.insert("1000 done", "x");
        Note underscore = repository.insert("a_b", "x");
        repository.insert("axb", "x");
        Note bang = repository.insert("wow!", "x");

        assertThat(repository.search("100%", 10, 0)).containsExactly(percent);
        assertThat(repository.search("a_b", 10, 0)).containsExactly(underscore);
        assertThat(repository.search("!", 10, 0)).containsExactly(bang);
        assertThat(repository.count("%")).isEqualTo(1);
    }

    @Test
    void searchWithSqlFragmentIsHarmless() {
        repository.insert("a", "b");

        assertThat(repository.search("'; DROP TABLE note; --", 10, 0)).isEmpty();
        assertThat(repository.count(null)).isEqualTo(1);
    }

    @Test
    void searchPagesNewestFirstAndOffsetBeyondEndIsEmpty() {
        Note n1 = repository.insert("n1", "x");
        Note n2 = repository.insert("n2", "x");
        Note n3 = repository.insert("n3", "x");

        assertThat(repository.search(null, 2, 0)).containsExactly(n3, n2);
        assertThat(repository.search(null, 2, 2)).containsExactly(n1);
        assertThat(repository.search(null, 2, 10)).isEmpty();
        assertThat(repository.count(null)).isEqualTo(3);
    }

    @Test
    void migrationAddsTimestampColumnsToAnOldTableWithoutLosingRows() throws Exception {
        String url = "jdbc:h2:mem:migration-test;DB_CLOSE_DELAY=-1";
        try (var connection = java.sql.DriverManager.getConnection(url);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE note (id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                    + "title VARCHAR(100) NOT NULL, description VARCHAR(1000) NOT NULL)");
            statement.execute("INSERT INTO note (title, description) VALUES ('old', 'row')");

            for (int run = 0; run < 2; run++) {
                new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).populate(connection);
            }

            try (var rs = statement.executeQuery("SELECT title, created_at, updated_at FROM note")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getString("title")).isEqualTo("old");
                assertThat(rs.getObject("created_at")).isNotNull();
                assertThat(rs.getObject("updated_at")).isNotNull();
                assertThat(rs.next()).isFalse();
            }
        }
    }

    @Test
    void updateOfMissingNoteReturnsFalse() {
        assertThat(repository.update(987654L, "t", "d")).isFalse();
    }

    @Test
    void deleteRemovesOnlyThatNote() {
        Note gone = repository.insert("gone", "x");
        Note kept = repository.insert("kept", "y");

        assertThat(repository.delete(gone.id())).isTrue();

        assertThat(repository.findAll()).containsExactly(kept);
    }

    @Test
    void deleteOfMissingNoteReturnsFalse() {
        assertThat(repository.delete(987654L)).isFalse();
    }

    @Test
    void valuesAreStoredUntrimmed() {
        Note stored = repository.insert("  padded title  ", "\tpadded description\n");

        Note read = repository.findById(stored.id()).orElseThrow();
        assertThat(read.title()).isEqualTo("  padded title  ");
        assertThat(read.description()).isEqualTo("\tpadded description\n");
    }

    @Test
    void quotesAndSqlFragmentsAreStoredLiterally() {
        String title = "x'); DROP TABLE note; --";
        String description = "\"quoted\" 'single' ; DELETE FROM note";

        Note stored = repository.insert(title, description);

        assertThat(repository.findById(stored.id())).contains(stored);
        assertThat(repository.findAll()).hasSize(1);
    }

    @Test
    void titleOf100AndDescriptionOf1000CharactersAreStored() {
        String title = "t".repeat(100);
        String description = "d".repeat(1000);

        Note stored = repository.insert(title, description);

        assertThat(repository.findById(stored.id())).contains(stored);
    }

    @Test
    void databaseRejectsEmptyAndSpaceOnlyValuesAsBackstop() {
        assertThatThrownBy(() -> repository.insert("", "d")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> repository.insert("   ", "d")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> repository.insert("t", "")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> repository.insert("t", "   ")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsOversizeValuesAsBackstop() {
        assertThatThrownBy(() -> repository.insert("t".repeat(101), "d"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> repository.insert("t", "d".repeat(1001)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // DDL commits, so this test runs outside the rolled-back test transaction and cleans up after itself.
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void schemaScriptCanRunAgainWithoutError() {
        Note stored = repository.insert("t", "d");
        try {
            ResourceDatabasePopulator populator = new ResourceDatabasePopulator(new ClassPathResource("schema.sql"));
            populator.execute(dataSource);

            assertThat(repository.findAll()).containsExactly(stored);
        } finally {
            repository.delete(stored.id());
        }
    }

    @Test
    void noteTableHasIdTitleDescriptionAndTimestampColumns() {
        List<String> columns = jdbc.sql("SELECT UPPER(column_name) FROM information_schema.columns "
                        + "WHERE UPPER(table_name) = 'NOTE' ORDER BY ordinal_position")
                .query(String.class)
                .list();

        assertThat(columns).containsExactly("ID", "TITLE", "DESCRIPTION", "CREATED_AT", "UPDATED_AT");
    }
}
