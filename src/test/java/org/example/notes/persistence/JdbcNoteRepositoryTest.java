package org.example.notes.persistence;

import org.example.notes.model.Note;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** REQ-007, REQ-001..005 (storage), BR-002/003 (backstop), BR-008. Runs on an in-memory H2 created from schema.sql. */
@JdbcTest
@Import(JdbcNoteRepository.class)
class JdbcNoteRepositoryTest {

    /** A clock the test can move; production uses the system UTC clock from ClockConfig. */
    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-15T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @TestConfiguration
    static class ClockTestConfig {
        @Bean
        MutableClock clock() {
            return new MutableClock();
        }
    }

    @Autowired
    private MutableClock clock;

    @Autowired
    private NoteRepository repository;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DataSource dataSource;

    // Keyed tests run without the test transaction (they commit), so every test removes what it stored.
    @AfterEach
    void removeStoredRows() {
        jdbc.sql("DELETE FROM create_request").update();
        jdbc.sql("DELETE FROM note").update();
    }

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

    // ---- REQ-005 (AD-02): insertIdempotent -------------------------------------------------------------------

    // The column is CHAR(64) and real fingerprints are 64 hex characters, so tests use 64-character values.
    private static final String FP_1 = "a".repeat(64);

    private long count(String table) {
        return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Long.class).single();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void insertIdempotentStoresNoteAndKeyTogether() {
        IdempotentInsert result = repository.insertIdempotent("key-1", FP_1, "t", "d");

        assertThat(result.created()).isTrue();
        assertThat(result.fingerprint()).isEqualTo(FP_1);
        assertThat(repository.findById(result.note().id())).contains(result.note());
        assertThat(count("create_request")).isEqualTo(1);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void sameKeyReturnsTheOriginalNoteAndStoredFingerprintWithoutASecondNote() {
        IdempotentInsert first = repository.insertIdempotent("key-1", FP_1, "t", "d");

        IdempotentInsert replay = repository.insertIdempotent("key-1", "b".repeat(64), "changed", "changed");

        assertThat(replay.created()).isFalse();
        assertThat(replay.note()).isEqualTo(first.note());
        assertThat(replay.fingerprint()).isEqualTo(FP_1);
        assertThat(count("note")).isEqualTo(1);
        assertThat(count("create_request")).isEqualTo(1);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void failedKeyInsertLeavesNoOrphanNote() {
        String tooLongKey = "k".repeat(65);

        assertThatThrownBy(() -> repository.insertIdempotent(tooLongKey, "fp", "t", "d"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(count("note")).isZero();
        assertThat(count("create_request")).isZero();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void differentKeysWithSameContentCreateTwoNotes() {
        IdempotentInsert a = repository.insertIdempotent("key-a", "fp", "t", "d");
        IdempotentInsert b = repository.insertIdempotent("key-b", "fp", "t", "d");

        assertThat(a.created()).isTrue();
        assertThat(b.created()).isTrue();
        assertThat(a.note().id()).isNotEqualTo(b.note().id());
        assertThat(count("note")).isEqualTo(2);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentInsertsWithTheSameKeyCreateExactlyOneNoteAndOneKey() throws Exception {
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<IdempotentInsert>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return repository.insertIdempotent("race-key", "fp", "t", "d");
                }));
            }
            start.countDown();

            List<IdempotentInsert> results = new ArrayList<>();
            for (Future<IdempotentInsert> future : futures) {
                results.add(future.get(20, TimeUnit.SECONDS));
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
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void keysOlderThan24HoursArePurgedWhenANewKeyIsStored() {
        repository.insertIdempotent("key-a", "fp", "a", "a");
        clock.advance(Duration.ofHours(23));
        repository.insertIdempotent("key-b", "fp", "b", "b");
        assertThat(count("create_request")).isEqualTo(2);

        clock.advance(Duration.ofHours(2));
        repository.insertIdempotent("key-c", "fp", "c", "c");

        List<String> keys = jdbc.sql("SELECT request_key FROM create_request ORDER BY request_key")
                .query(String.class).list();
        assertThat(keys).containsExactly("key-b", "key-c");
        assertThat(count("note")).isEqualTo(3);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void deletingTheNoteReleasesItsKeyForANewNote() {
        IdempotentInsert first = repository.insertIdempotent("key-1", "fp", "t", "d");
        repository.delete(first.note().id());
        assertThat(count("create_request")).isZero();

        IdempotentInsert again = repository.insertIdempotent("key-1", "fp", "t", "d");

        assertThat(again.created()).isTrue();
        assertThat(again.note().id()).isNotEqualTo(first.note().id());
    }

    @Test
    void createRequestTableHasTheDesignedColumns() {
        List<String> columns = jdbc.sql("SELECT UPPER(column_name) FROM information_schema.columns "
                        + "WHERE UPPER(table_name) = 'CREATE_REQUEST' ORDER BY ordinal_position")
                .query(String.class)
                .list();

        assertThat(columns).containsExactly("REQUEST_KEY", "NOTE_ID", "REQUEST_FINGERPRINT", "CREATED_AT");
    }
}
