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
        assertThat(repository.findById(target.id())).contains(new Note(target.id(), "new", "new text"));
        assertThat(repository.findById(other.id())).contains(other);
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

        assertThat(repository.findById(stored.id())).contains(new Note(stored.id(), title, description));
        assertThat(repository.findAll()).hasSize(1);
    }

    @Test
    void titleOf100AndDescriptionOf1000CharactersAreStored() {
        String title = "t".repeat(100);
        String description = "d".repeat(1000);

        Note stored = repository.insert(title, description);

        assertThat(repository.findById(stored.id())).contains(new Note(stored.id(), title, description));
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
    void noteTableHasExactlyIdTitleAndDescriptionColumns() {
        List<String> columns = jdbc.sql("SELECT UPPER(column_name) FROM information_schema.columns "
                        + "WHERE UPPER(table_name) = 'NOTE' ORDER BY ordinal_position")
                .query(String.class)
                .list();

        assertThat(columns).containsExactly("ID", "TITLE", "DESCRIPTION");
    }
}
