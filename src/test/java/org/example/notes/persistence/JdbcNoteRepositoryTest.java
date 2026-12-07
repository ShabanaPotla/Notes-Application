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
    void searchMatchesTitleCaseInsensitive() {
        Note hello = repository.create(new NoteInput("Hello", "irrelevant"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("Other", "does not match"));

        List<Note> results = repository.search("heL");

        assertEquals(List.of(hello.id()), results.stream().map(Note::id).toList());
    }

    @Test
    void searchMatchesDescriptionCaseInsensitive() {
        repository.create(new NoteInput("other", "does not match"));
        clock.advance(Duration.ofMillis(1));
        Note world = repository.create(new NoteInput("irrelevant", "Contains World somewhere"));

        List<Note> results = repository.search("woR");

        assertEquals(List.of(world.id()), results.stream().map(Note::id).toList());
    }

    @Test
    void searchNoMatchReturnsEmptyList() {
        repository.create(new NoteInput("hello", "world"));
        repository.create(new NoteInput("another", "note"));

        assertTrue(repository.search("does-not-exist").isEmpty());
    }

    @Test
    void searchPreservesNewestFirstOrdering() {
        Note older = repository.create(new NoteInput("alpha", "match"));
        clock.advance(Duration.ofSeconds(1));
        Note newer = repository.create(new NoteInput("beta", "match"));

        List<Note> results = repository.search("match");

        assertEquals(List.of(newer.id(), older.id()), results.stream().map(Note::id).toList());
    }

    @Test
    void searchTreatsPercentUnderscoreBackslashLiterally() {
        String title = "100%_\\done";
        String description = "Contains % and _ and \\ literally";
        Note created = repository.create(new NoteInput(title, description));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("unrelated", "percentages 100 and underscores _ without percent sign"));

        assertEquals(List.of(created.id()), repository.search("%_\\").stream().map(Note::id).toList());
    }

    @Test
    void searchMatchesPercentLiterallyNotAsWildcard() {
        Note percent = repository.create(new NoteInput("100% match", "contains percent: %"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("no percent here", "completely unrelated"));

        List<Note> results = repository.search("%");

        assertEquals(List.of(percent.id()), results.stream().map(Note::id).toList());
    }

    @Test
    void searchMatchesUnderscoreLiterallyNotAsWildcard() {
        Note underscore = repository.create(new NoteInput("has_under", "contains underscore _"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("hasXunder", "would match if _ were wildcard but must not"));

        List<Note> results = repository.search("_");

        assertEquals(List.of(underscore.id()), results.stream().map(Note::id).toList());
    }

    @Test
    void searchMatchesBackslashLiterally() {
        Note backslash = repository.create(new NoteInput("path", "C:\\temp\\notes"));
        clock.advance(Duration.ofMillis(1));
        repository.create(new NoteInput("other", "no slashes here"));

        List<Note> results = repository.search("\\");

        assertEquals(List.of(backslash.id()), results.stream().map(Note::id).toList());
    }

    @Test
    void searchIsNewestFirstWithIdAsTieBreaker() {
        Note older = repository.create(new NoteInput("match", "x"));
        clock.advance(Duration.ofSeconds(1));
        Note newer = repository.create(new NoteInput("match", "y"));
        Note sameInstantAsNewer = repository.create(new NoteInput("match", "z"));

        List<Note> results = repository.search("match");

        assertEquals(List.of(sameInstantAsNewer.id(), newer.id(), older.id()), results.stream().map(Note::id).toList());
    }
}