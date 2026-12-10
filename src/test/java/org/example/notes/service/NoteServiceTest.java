package org.example.notes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.example.notes.model.CreateResult;
import org.example.notes.model.Note;
import org.example.notes.model.NotFoundException;
import org.example.notes.validation.NoteValidator;
import org.example.notes.validation.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NoteServiceTest {

    private FakeNoteRepository repository;
    private NoteService service;

    @BeforeEach
    void setUp() {
        repository = new FakeNoteRepository();
        service = new NoteService(repository, new NoteValidator());
    }

    @Test
    void createPassesTrimmedValuesToTheRepository() {
        CreateResult result = service.create("key-1", "  Title  ", "\n Body \t");

        assertFalse(result.replay());
        assertEquals("Title", result.note().title());
        assertEquals("Body", result.note().description());
        assertEquals(1, repository.calls);
    }

    @Test
    void replayFlagIsReturned() {
        service.create("key-1", "t", "d");

        CreateResult again = service.create("key-1", "t", "d");

        assertTrue(again.replay());
        assertEquals(1, repository.notes.size());
    }

    @Test
    void invalidCreateMakesNoRepositoryCall() {
        assertThrows(ValidationException.class, () -> service.create("key-1", "", "d"));
        assertThrows(ValidationException.class, () -> service.create("key-1", "t", "   "));
        assertThrows(ValidationException.class, () -> service.create("key-1", null, null));
        assertThrows(ValidationException.class, () -> service.create("key-1", "t".repeat(101), "d"));

        assertEquals(0, repository.calls);
    }

    @Test
    void invalidUpdateMakesNoCallAndLeavesStoredNoteUnchanged() {
        Note stored = service.create("key-1", "old", "old body").note();
        int callsBefore = repository.calls;

        assertThrows(ValidationException.class, () -> service.update(stored.id(), "", "new"));
        assertThrows(ValidationException.class, () -> service.update(stored.id(), "new", "d".repeat(2001)));

        assertEquals(callsBefore, repository.calls);
        assertEquals(stored, repository.notes.get(stored.id()));
    }

    @Test
    void updateWithMissingFieldsReportsExactlyTheMissingFieldsAndKeepsTheNote() {
        Note stored = service.create("key-1", "old", "old body").note();
        int callsBefore = repository.calls;

        ValidationException noTitle =
                assertThrows(ValidationException.class, () -> service.update(stored.id(), null, "d"));
        assertEquals(Set.of("title"), noTitle.fields().keySet());
        assertEquals("Title is required.", noTitle.fields().get("title"));

        ValidationException noDescription =
                assertThrows(ValidationException.class, () -> service.update(stored.id(), "t", null));
        assertEquals(Set.of("description"), noDescription.fields().keySet());
        assertEquals("Description is required.", noDescription.fields().get("description"));

        ValidationException neither =
                assertThrows(ValidationException.class, () -> service.update(stored.id(), null, null));
        assertEquals(Set.of("title", "description"), neither.fields().keySet());

        assertEquals(callsBefore, repository.calls);
        assertEquals(stored, repository.notes.get(stored.id()));
        assertEquals(stored, service.get(stored.id()));
    }

    @Test
    void updateStoresTrimmedValues() {
        Note stored = service.create("key-1", "old", "old body").note();

        Note updated = service.update(stored.id(), " new ", " new body ");

        assertEquals("new", updated.title());
        assertEquals("new body", updated.description());
    }

    @Test
    void updateAndDeleteOfUnknownIdBehaveIdentically() {
        NotFoundException update = assertThrows(NotFoundException.class, () -> service.update(42, "t", "d"));
        NotFoundException delete = assertThrows(NotFoundException.class, () -> service.delete(42));

        assertEquals("Note not found.", update.getMessage());
        assertEquals(update.getMessage(), delete.getMessage());
        assertTrue(repository.notes.isEmpty());
    }

    @Test
    void getUnknownIdThrowsNotFound() {
        assertThrows(NotFoundException.class, () -> service.get(7));
    }

    @Test
    void deleteRemovesTheNoteAndListIsNewestFirst() {
        Note first = service.create("k1", "first", "d").note();
        Note second = service.create("k2", "second", "d").note();

        service.delete(first.id());

        assertEquals(List.of(second), service.list());
        assertEquals(second, service.get(second.id()));
    }

    @Test
    void searchWithNullDelegatesToList() {
        service.create("k1", "first", "d");
        service.create("k2", "second", "d");

        repository.calls = 0;

        List<Note> result = service.search(null);

        assertEquals(service.list(), result);
        assertEquals(1, repository.findAllCalls);
        assertEquals(0, repository.searchCalls);
    }

    @Test
    void searchWithBlankOrWhitespaceDelegatesToList() {
        service.create("k1", "first", "d");
        service.create("k2", "second", "d");

        repository.calls = 0;

        List<Note> blank = service.search("");
        assertEquals(service.list(), blank);

        List<Note> whitespace = service.search("   \n\t ");
        assertEquals(service.list(), whitespace);

        assertEquals(2, repository.findAllCalls);
        assertEquals(0, repository.searchCalls);
    }

    @Test
    void searchWithNonBlankDelegatesToRepositorySearchWithTrimmedQuery() {
        Note first = service.create("k1", "first title", "d").note();
        service.create("k2", "second title", "d");

        repository.calls = 0;

        List<Note> result = service.search("  first  ");

        assertEquals(List.of(first), result);
        assertEquals(0, repository.findAllCalls);
        assertEquals(1, repository.searchCalls);
        assertEquals("first", repository.lastSearchQuery);
    }
}
