package org.example.notes.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.example.notes.TestClock;
import org.example.notes.model.Note;
import org.example.notes.model.NoteInput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JdbcNoteRepositoryTest {

    private static final String EMOJI = "😀";

    private Database database;
    private TestClock clock;
    private JdbcNoteRepository repository;

    @BeforeEach
    void setUp() {
        database = Database.inMemory("repo-" + UUID.randomUUID());
        clock = new TestClock();
        repository = new JdbcNoteRepository(database, clock);
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    @Test
    void createAndFindById() {
        Note created = repository.create(new NoteInput("Title", "Body"));

        Note found = repository.findById(created.id()).orElseThrow();

        assertEquals(created, found);
        assertEquals("Title", found.title());
        assertEquals("Body", found.description());
        assertEquals(TestClock.START, found.createdAt());
        assertEquals(TestClock.START, found.updatedAt());
    }

    @Test
    void findAllOnEmptyDatabaseIsEmpty() {
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void findAllIsNewestFirstWithIdAsTieBreaker() {
        Note first = repository.create(new NoteInput("first", "d"));
        clock.advance(Duration.ofSeconds(1));
        Note second = repository.create(new NoteInput("second", "d"));
        Note sameInstantAsSecond = repository.create(new NoteInput("third", "d"));

        List<Note> all = repository.findAll();

        assertEquals(List.of(sameInstantAsSecond.id(), second.id(), first.id()),
                all.stream().map(Note::id).toList());
    }

    @Test
    void searchMatchesTitleContains() {
        Note first = repository.create(new NoteInput("Hello world", "alpha"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("Other", "beta"));

        List<Note> results = repository.search("world");

        assertEquals(List.of(first), results);
    }

    @Test
    void searchMatchesDescriptionContains() {
        repository.create(new NoteInput("One", "lorem"));
        clock.advance(Duration.ofMillis(1));
        Note second = repository.create(new NoteInput("Two", "has unique needle here"));

        List<Note> results = repository.search("needle");

        assertEquals(List.of(second), results);
    }

    @Test
    void searchIsCaseInsensitive() {
        Note created = repository.create(new NoteInput("MiXeD CaSe", "Body"));

        assertEquals(List.of(created), repository.search("mixed"));
        assertEquals(List.of(created), repository.search("CASE"));
        assertEquals(List.of(created), repository.search("mIxEd cAsE"));
    }

    @Test
    void searchTreatsPercentAndUnderscoreLiterally() {
        Note percent = repository.create(new NoteInput("100% real", "d"));
        clock.advance(Duration.ofMillis(1));
        Note underscore = repository.create(new NoteInput("a_b", "d"));

        assertEquals(List.of(percent), repository.search("%"));
        assertEquals(List.of(underscore), repository.search("_"));
    }

    @Test
    void searchIsNewestFirstWhenMultipleMatches() {
        Note first = repository.create(new NoteInput("match", "first"));
        clock.advance(Duration.ofSeconds(1));
        Note second = repository.create(new NoteInput("match", "second"));
        clock.advance(Duration.ofSeconds(1));
        Note third = repository.create(new NoteInput("match", "third"));

        List<Note> results = repository.search("match");

        assertEquals(List.of(third, second, first), results);
    }

    @Test
    void findByIdOfUnknownIdIsEmpty() {
        assertEquals(Optional.empty(), repository.findById(999));
    }

    @Test
    void updateChangesContentAndUpdatedAtOnly() {
        Note created = repository.create(new NoteInput("old", "old body"));
        clock.advance(Duration.ofMinutes(5));

        Note updated = repository.update(created.id(), new NoteInput("new", "new body")).orElseThrow();

        assertEquals(created.id(), updated.id());
        assertEquals("new", updated.title());
        assertEquals("new body", updated.description());
        assertEquals(created.createdAt(), updated.createdAt());
        assertEquals(TestClock.START.plus(Duration.ofMinutes(5)), updated.updatedAt());
        assertEquals(updated, repository.findById(created.id()).orElseThrow());
    }

    @Test
    void updateOfUnknownIdReportsNotFoundAndChangesNothing() {
        Note existing = repository.create(new NoteInput("keep", "me"));

        assertEquals(Optional.empty(), repository.update(existing.id() + 100, new NoteInput("x", "y")));

        assertEquals(List.of(existing), repository.findAll());
    }

    @Test
    void deleteRemovesNoteAndUnknownIdReportsFalse() {
        Note keep = repository.create(new NoteInput("keep", "k"));
        Note gone = repository.create(new NoteInput("gone", "g"));

        assertTrue(repository.delete(gone.id()));
        assertFalse(repository.delete(gone.id()));
        assertFalse(repository.delete(gone.id() + 1000));

        assertEquals(List.of(keep), repository.findAll());
    }

    @Test
    void sqlSpecialCharactersAreStoredLiterally() {
        String title = "x'; DROP TABLE note; --";
        String description = "it's \"quoted\" ; -- /* comment */ ?";

        Note created = repository.create(new NoteInput(title, description));

        Note found = repository.findById(created.id()).orElseThrow();
        assertEquals(title, found.title());
        assertEquals(description, found.description());
        assertEquals(1, repository.findAll().size());
    }

    @Test
    void emojiAtTheLimitRoundTripInTheRealColumns() {
        String title = EMOJI.repeat(100);
        String description = EMOJI.repeat(2000);
        assertEquals(200, title.length());
        assertEquals(4000, description.length());

        Note created = repository.create(new NoteInput(title, description));

        Note found = repository.findById(created.id()).orElseThrow();
        assertEquals(title, found.title());
        assertEquals(description, found.description());
    }

    @Test
    void insertBeyondTheColumnSizeFailsAtTheDatabase() {
        PersistenceException title = assertThrows(PersistenceException.class,
                () -> repository.create(new NoteInput(EMOJI.repeat(101), "d")));
        PersistenceException description = assertThrows(PersistenceException.class,
                () -> repository.create(new NoteInput("t", EMOJI.repeat(2001))));

        assertEquals("22001", assertInstanceOf(SQLException.class, title.getCause()).getSQLState());
        assertEquals("22001", assertInstanceOf(SQLException.class, description.getCause()).getSQLState());
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void searchOrderingIsNewestFirstAndDeterministic() {
        Note first = repository.create(new NoteInput("match", "first"));
        clock.advance(Duration.ofSeconds(1));
        Note second = repository.create(new NoteInput("match", "second"));
        clock.advance(Duration.ofSeconds(1));
        Note third = repository.create(new NoteInput("match", "third"));

        assertEquals(List.of(third, second, first), repository.search("match"));
    }

    @Test
    void dataSurvivesManyOperations() {
        for (int i = 0; i < 50; i++) {
            repository.create(new NoteInput("t" + i, "d" + i));
            clock.advance(Duration.ofMillis(1));
        }
        List<Note> all = repository.findAll();
        repository.delete(all.get(0).id());
        repository.update(all.get(1).id(), new NoteInput("changed", "changed"));

        List<Note> after = repository.findAll();

        assertEquals(49, after.size());
        assertEquals("changed", after.get(0).title());
        assertEquals("t0", after.get(48).title());
    }

    @Test
    void search_matches_title_case_insensitive() {
        Note match = repository.create(new NoteInput("HeLLo WoRLd", "alpha"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("Other", "beta"));

        assertEquals(List.of(match), repository.search("hello"));
        assertEquals(List.of(match), repository.search("WORLD"));
        assertEquals(List.of(match), repository.search("hElLo wOrLd"));
    }

    @Test
    void search_matches_description_case_insensitive() {
        repository.create(new NoteInput("First", "alpha"));
        clock.advance(Duration.ofMillis(1));
        Note match = repository.create(new NoteInput("Second", "Contains NeEdLe Here"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("Third", "gamma"));

        assertEquals(List.of(match), repository.search("needle"));
        assertEquals(List.of(match), repository.search("NEEDLE"));
        assertEquals(List.of(match), repository.search("nEeDlE"));
    }

    @Test
    void search_returns_empty_when_no_match() {
        repository.create(new NoteInput("Hello", "World"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("Other", "Thing"));

        assertTrue(repository.search("nope").isEmpty());
        assertTrue(repository.search("xyz").isEmpty());
    }

    @Test
    void search_treats_percent_and_underscore_literally() {
        Note percent = repository.create(new NoteInput("contains 100% value", "alpha"));
        clock.advance(Duration.ofMillis(1));
        Note underscore = repository.create(new NoteInput("contains a_b token", "beta"));
        clock.advance(Duration.ofMillis(1));
        Note both = repository.create(new NoteInput("mix % and _ together", "gamma"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("plain", "no special chars"));

        // Ensure searching for '%' does not act as a wildcard returning everything.
        List<Note> percentResults = repository.search("%");
        assertEquals(List.of(both, percent), percentResults);

        // Ensure searching for '_' matches notes containing literal underscore.
        List<Note> underscoreResults = repository.search("_");
        assertEquals(List.of(both, underscore), underscoreResults);

        // Ensure ordering is newest first when multiple results match.
        assertEquals(List.of(both, percent), percentResults);
        assertEquals(List.of(both, underscore), underscoreResults);
    }
}