package org.example.notes.persistence;

import org.example.notes.model.Note;
import org.example.notes.model.NoteSummary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Persistence tests on an in-memory H2 created from the real schema.sql. Covers REQ-002 (store), REQ-005 (keyed insert,
 * replay, concurrency), REQ-006 and REQ-007 (list, newest first, summaries), REQ-014 (update), REQ-020 (delete,
 * cascade), REQ-027 (database backstop), D-5 (created_at is UTC). Every test commits (no test transaction), so each
 * test removes what it stored.
 */
@JdbcTest
@Import(JdbcNoteRepository.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcNoteRepositoryTest {

    // The column is CHAR(64) and real fingerprints are 64 hex characters, so tests use 64-character values.
    private static final String FP_1 = "a".repeat(64);
    private static final String FP_2 = "b".repeat(64);

    private final AtomicInteger keyCounter = new AtomicInteger();

    @Autowired
    private NoteRepository repository;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void removeStoredRows() {
        jdbc.sql("DELETE FROM create_request").update();
        jdbc.sql("DELETE FROM note").update();
    }

    private Note store(String title, String description) {
        String key = "key-" + keyCounter.incrementAndGet();
        return repository.insertIdempotent(key, FP_1, title, description).note();
    }

    private long count(String table) {
        return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Long.class).single();
    }

    @Test
    @DisplayName("REQ-002: insert returns the note with a generated id and reads back the stored values")
    void insertReturnsNoteWithGeneratedIdAndReadsBack() {
        IdempotentInsert result = repository.insertIdempotent("key-1", FP_1, "Shopping", "Milk and eggs");

        assertThat(result.created()).isTrue();
        assertThat(result.fingerprint()).isEqualTo(FP_1);
        assertThat(result.note().id()).isPositive();
        assertThat(repository.findById(result.note().id()))
                .contains(new Note(result.note().id(), "Shopping", "Milk and eggs"));
        assertThat(count("create_request")).isEqualTo(1);
    }

    @Test
    @DisplayName("REQ-006 REQ-009: an empty table gives an empty summary list")
    void findAllSummariesOnEmptyTableReturnsEmptyList() {
        assertThat(repository.findAllSummaries()).isEmpty();
    }

    @Test
    @DisplayName("REQ-006 REQ-007: summaries hold id and title only, newest (highest id) first")
    void findAllSummariesReturnsNewestFirstWithTitleOnly() {
        Note first = store("first", "a");
        Note second = store("second", "b");
        Note third = store("third", "c");

        assertThat(repository.findAllSummaries()).containsExactly(
                new NoteSummary(third.id(), "third"),
                new NoteSummary(second.id(), "second"),
                new NoteSummary(first.id(), "first"));
    }

    @Test
    @DisplayName("REQ-008: findById returns the stored note")
    void findByIdReturnsStoredNote() {
        Note stored = store("t", "d");

        assertThat(repository.findById(stored.id())).contains(stored);
    }

    @Test
    @DisplayName("REQ-017: findById of a missing note is empty")
    void findByIdOfMissingNoteIsEmpty() {
        assertThat(repository.findById(987654L)).isEqualTo(Optional.empty());
    }

    @Test
    @DisplayName("REQ-014: update replaces both fields of that note only")
    void updateReplacesBothFieldsOfThatNoteOnly() {
        Note target = store("old", "old text");
        Note other = store("other", "other text");

        boolean updated = repository.update(target.id(), "new", "new text");

        assertThat(updated).isTrue();
        assertThat(repository.findById(target.id())).contains(new Note(target.id(), "new", "new text"));
        assertThat(repository.findById(other.id())).contains(other);
    }

    @Test
    @DisplayName("REQ-017: update of a missing note returns false and changes nothing")
    void updateOfMissingNoteReturnsFalse() {
        Note existing = store("t", "d");

        assertThat(repository.update(987654L, "x", "y")).isFalse();

        assertThat(repository.findById(existing.id())).contains(existing);
    }

    @Test
    @DisplayName("REQ-020: delete removes only that note")
    void deleteRemovesOnlyThatNote() {
        Note gone = store("gone", "x");
        Note kept = store("kept", "y");

        assertThat(repository.delete(gone.id())).isTrue();

        assertThat(repository.findAllSummaries()).containsExactly(new NoteSummary(kept.id(), "kept"));
    }

    @Test
    @DisplayName("REQ-023: delete of a missing note returns false and changes nothing")
    void deleteOfMissingNoteReturnsFalse() {
        Note existing = store("t", "d");

        assertThat(repository.delete(987654L)).isFalse();

        assertThat(repository.findById(existing.id())).contains(existing);
    }

    @Test
    @DisplayName("REQ-020 REQ-005: deleting the note removes its key row (cascade)")
    void deletingTheNoteRemovesItsKeyRow() {
        Note note = repository.insertIdempotent("key-cascade", FP_1, "t", "d").note();
        assertThat(count("create_request")).isEqualTo(1);

        repository.delete(note.id());

        assertThat(count("create_request")).isZero();
        assertThat(count("note")).isZero();
    }

    @Test
    @DisplayName("REQ-005 REQ-020: after the note is deleted the key can be used for a new note")
    void deletingTheNoteReleasesItsKeyForANewNote() {
        IdempotentInsert first = repository.insertIdempotent("key-1", FP_1, "t", "d");
        repository.delete(first.note().id());

        IdempotentInsert again = repository.insertIdempotent("key-1", FP_1, "t", "d");

        assertThat(again.created()).isTrue();
        assertThat(again.note().id()).isNotEqualTo(first.note().id());
    }

    @Test
    @DisplayName("Q-011 REQ-002: values are stored untrimmed")
    void valuesAreStoredUntrimmed() {
        Note stored = store("  padded title  ", "\tpadded description\n");

        Note read = repository.findById(stored.id()).orElseThrow();
        assertThat(read.title()).isEqualTo("  padded title  ");
        assertThat(read.description()).isEqualTo("\tpadded description\n");
    }

    @Test
    @DisplayName("REQ-031 REQ-033: quotes and SQL fragments are stored literally (parameterised SQL)")
    void quotesAndSqlFragmentsAreStoredLiterally() {
        String title = "x'); DROP TABLE note; --";
        String description = "\"quoted\" 'single' ; DELETE FROM note";

        Note stored = store(title, description);

        assertThat(repository.findById(stored.id())).contains(new Note(stored.id(), title, description));
        assertThat(repository.findAllSummaries()).hasSize(1);
    }

    @Test
    @DisplayName("Q-004: a title of 100 and a description of 1000 characters are stored")
    void titleOf100AndDescriptionOf1000CharactersAreStored() {
        String title = "t".repeat(100);
        String description = "d".repeat(1000);

        Note stored = store(title, description);

        assertThat(repository.findById(stored.id())).contains(new Note(stored.id(), title, description));
    }

    @Test
    @DisplayName("REQ-024 REQ-025 REQ-027: the database rejects empty and space-only values (backstop), nothing stored")
    void databaseRejectsEmptyAndSpaceOnlyValuesAsBackstop() {
        assertThatThrownBy(() -> repository.insertIdempotent("k1", FP_1, "", "d"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> repository.insertIdempotent("k2", FP_1, "   ", "d"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> repository.insertIdempotent("k3", FP_1, "t", ""))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> repository.insertIdempotent("k4", FP_1, "t", "   "))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(count("note")).isZero();
        assertThat(count("create_request")).isZero();
    }

    @Test
    @DisplayName("REQ-027: the database rejects oversize values (backstop)")
    void databaseRejectsOversizeValuesAsBackstop() {
        assertThatThrownBy(() -> repository.insertIdempotent("k1", FP_1, "t".repeat(101), "d"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> repository.insertIdempotent("k2", FP_1, "t", "d".repeat(1001)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("REQ-027 REQ-014: the database rejects a blank update (backstop) and the note stays unchanged")
    void databaseRejectsBlankUpdateAsBackstop() {
        Note stored = store("t", "d");

        assertThatThrownBy(() -> repository.update(stored.id(), "   ", "d"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(repository.findById(stored.id())).contains(stored);
    }

    @Test
    @DisplayName("RB-Q5: schema.sql can run again on an existing database without error or data change")
    void schemaScriptCanRunAgainWithoutError() {
        Note stored = store("t", "d");

        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(dataSource);

        assertThat(repository.findById(stored.id())).contains(stored);
        assertThat(count("note")).isEqualTo(1);
    }

    @Test
    @DisplayName("REQ-002: the note table has exactly the id, title and description columns")
    void noteTableHasExactlyIdTitleAndDescriptionColumns() {
        List<String> columns = jdbc.sql("SELECT UPPER(column_name) FROM information_schema.columns "
                        + "WHERE UPPER(table_name) = 'NOTE' ORDER BY ordinal_position")
                .query(String.class)
                .list();

        assertThat(columns).containsExactly("ID", "TITLE", "DESCRIPTION");
    }

    @Test
    @DisplayName("REQ-005: the create_request table has the designed columns")
    void createRequestTableHasTheDesignedColumns() {
        List<String> columns = jdbc.sql("SELECT UPPER(column_name) FROM information_schema.columns "
                        + "WHERE UPPER(table_name) = 'CREATE_REQUEST' ORDER BY ordinal_position")
                .query(String.class)
                .list();

        assertThat(columns).containsExactly("REQUEST_KEY", "NOTE_ID", "REQUEST_FINGERPRINT", "CREATED_AT");
    }

    @Test
    @DisplayName("REQ-005: the same key returns the original note and stored fingerprint without a second note")
    void sameKeyReturnsTheOriginalNoteAndStoredFingerprintWithoutASecondNote() {
        IdempotentInsert first = repository.insertIdempotent("key-1", FP_1, "t", "d");

        IdempotentInsert replay = repository.insertIdempotent("key-1", FP_2, "changed", "changed");

        assertThat(replay.created()).isFalse();
        assertThat(replay.note()).isEqualTo(first.note());
        assertThat(replay.fingerprint()).isEqualTo(FP_1);
        assertThat(count("note")).isEqualTo(1);
        assertThat(count("create_request")).isEqualTo(1);
    }

    @Test
    @DisplayName("REQ-005: a failed key insert leaves no orphan note")
    void failedKeyInsertLeavesNoOrphanNote() {
        String tooLongKey = "k".repeat(65);

        assertThatThrownBy(() -> repository.insertIdempotent(tooLongKey, "fp", "t", "d"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(count("note")).isZero();
        assertThat(count("create_request")).isZero();
    }

    @Test
    @DisplayName("REQ-005 Q-003: different keys with the same content create two notes")
    void differentKeysWithSameContentCreateTwoNotes() {
        IdempotentInsert a = repository.insertIdempotent("key-a", FP_1, "t", "d");
        IdempotentInsert b = repository.insertIdempotent("key-b", FP_1, "t", "d");

        assertThat(a.created()).isTrue();
        assertThat(b.created()).isTrue();
        assertThat(a.note().id()).isNotEqualTo(b.note().id());
        assertThat(count("note")).isEqualTo(2);
    }

    @Test
    @DisplayName("REQ-005: concurrent inserts with the same key give one note, one key row, one created=true")
    void concurrentInsertsWithTheSameKeyCreateExactlyOneNoteAndOneKey() throws Exception {
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<IdempotentInsert>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("start latch timed out");
                    }
                    return repository.insertIdempotent("race-key", FP_1, "t", "d");
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).as("all workers ready").isTrue();
            start.countDown();

            List<IdempotentInsert> results = new ArrayList<>();
            for (Future<IdempotentInsert> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }

            assertThat(results).filteredOn(IdempotentInsert::created).hasSize(1);
            assertThat(results).extracting(r -> r.note().id()).containsOnly(results.get(0).note().id());
            assertThat(count("note")).isEqualTo(1);
            assertThat(count("create_request")).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("D-5 REQ-005: created_at is UTC wall-clock time, bracketed by UTC now before and after")
    void createdAtIsUtcBracketedByNowBeforeAndAfter() {
        LocalDateTime before = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);

        repository.insertIdempotent("key-utc", FP_1, "t", "d");

        LocalDateTime after = LocalDateTime.now(ZoneOffset.UTC).plus(1, ChronoUnit.MICROS);
        LocalDateTime stored = jdbc.sql("SELECT created_at FROM create_request WHERE request_key = :key")
                .param("key", "key-utc")
                .query((rs, rowNum) -> rs.getObject("created_at", LocalDateTime.class))
                .single();
        assertThat(stored).isBetween(before, after);
    }
}
