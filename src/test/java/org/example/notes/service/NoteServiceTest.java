package org.example.notes.service;

import org.example.notes.model.Note;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** REQ-001..005, REQ-012, BR-007. Uses a hand-written fake, no Mockito. */
class NoteServiceTest {

    private FakeNoteRepository repository;
    private NoteService service;

    @BeforeEach
    void setUp() {
        repository = new FakeNoteRepository();
        service = new NoteService(repository);
    }

    @Test
    void createReturnsNoteWithId() {
        Note note = service.create("Title", "Description");

        assertThat(note.id()).isPositive();
        assertThat(note.title()).isEqualTo("Title");
        assertThat(note.description()).isEqualTo("Description");
    }

    @Test
    void listIsEmptyWhenNothingStored() {
        assertThat(service.list(null, null, null).items()).isEmpty();
    }

    @Test
    void listReturnsStoredNotesNewestFirst() {
        Note a = service.create("a", "1");
        Note b = service.create("b", "2");

        assertThat(service.list(null, null, null).items()).containsExactly(b, a);
    }

    @Test
    void createSetsEqualCreatedAndUpdatedTimestamps() {
        Note note = service.create("t", "d");

        assertThat(note.createdAt()).isNotNull().isEqualTo(note.updatedAt());
    }

    @Test
    void listWithoutArgumentsReturnsEverythingWithTotal() {
        service.create("a", "1");
        service.create("b", "2");

        NotePage page = service.list(null, null, null);

        assertThat(page.items()).hasSize(2);
        assertThat(page.total()).isEqualTo(2);
    }

    @Test
    void listPagesNewestFirstAndReportsTotal() {
        for (int i = 1; i <= 5; i++) {
            service.create("note" + i, "text");
        }

        NotePage second = service.list(null, 2, 2);

        assertThat(second.items()).extracting(Note::title).containsExactly("note3", "note2");
        assertThat(second.total()).isEqualTo(5);
    }

    @Test
    void listFiltersCaseInsensitivelyOnTitleOrDescription() {
        service.create("Groceries", "milk");
        service.create("Work", "Send REPORT");
        service.create("Other", "nothing");

        assertThat(service.list("groc", null, null).items()).extracting(Note::title).containsExactly("Groceries");
        assertThat(service.list("report", null, null).items()).extracting(Note::title).containsExactly("Work");
        assertThat(service.list("report", null, null).total()).isEqualTo(1);
    }

    @Test
    void blankQueryMeansNoFilter() {
        service.create("a", "1");

        assertThat(service.list("   ", null, null).total()).isEqualTo(1);
    }

    @Test
    void queryWithNoMatchReturnsEmptyPageWithZeroTotal() {
        service.create("a", "1");

        NotePage page = service.list("zzz", null, null);

        assertThat(page.items()).isEmpty();
        assertThat(page.total()).isZero();
    }

    @Test
    void offsetBeyondTotalReturnsEmptyItemsButRealTotal() {
        service.create("a", "1");

        NotePage page = service.list(null, 10, 50);

        assertThat(page.items()).isEmpty();
        assertThat(page.total()).isEqualTo(1);
    }

    @Test
    void getReturnsExistingNote() {
        Note stored = service.create("a", "1");

        assertThat(service.get(stored.id())).isEqualTo(stored);
    }

    @Test
    void getOfMissingNoteThrowsNotFound() {
        assertThatThrownBy(() -> service.get(42))
                .isInstanceOf(NoteNotFoundException.class)
                .hasMessage("Note 42 not found");
    }

    @Test
    void updateReplacesNote() {
        Note stored = service.create("old", "old");

        Note updated = service.update(stored.id(), "new", "new text");

        assertThat(updated.title()).isEqualTo("new");
        assertThat(updated.createdAt()).isEqualTo(stored.createdAt());
        assertThat(updated.updatedAt()).isAfter(stored.updatedAt());
        assertThat(service.get(stored.id())).isEqualTo(updated);
    }

    @Test
    void updateOfMissingNoteThrowsNotFound() {
        assertThatThrownBy(() -> service.update(7, "t", "d"))
                .isInstanceOf(NoteNotFoundException.class)
                .hasMessage("Note 7 not found");
    }

    @Test
    void updateDoesNotChangeOtherNotes() {
        Note target = service.create("target", "x");
        Note other = service.create("other", "y");

        service.update(target.id(), "changed", "z");

        assertThat(service.get(other.id())).isEqualTo(other);
    }

    @Test
    void deleteRemovesNote() {
        Note stored = service.create("a", "1");

        service.delete(stored.id());

        assertThatThrownBy(() -> service.get(stored.id())).isInstanceOf(NoteNotFoundException.class);
        assertThat(service.list(null, null, null).items()).isEmpty();
    }

    @Test
    void deleteOfMissingNoteThrowsNotFound() {
        assertThatThrownBy(() -> service.delete(5)).isInstanceOf(NoteNotFoundException.class);
    }

    @Test
    void notFoundExceptionCarriesTheId() {
        assertThatThrownBy(() -> service.get(99))
                .isInstanceOfSatisfying(NoteNotFoundException.class, e -> assertThat(e.getId()).isEqualTo(99));
    }

    @Test
    void repositoryFailureIsNotHidden() {
        IllegalStateException failure = new IllegalStateException("database down");
        repository.failWith(failure);

        assertThatThrownBy(() -> service.list(null, null, null)).isSameAs(failure);
        assertThatThrownBy(() -> service.create("t", "d")).isSameAs(failure);
        assertThatThrownBy(() -> service.get(1)).isSameAs(failure);
        assertThatThrownBy(() -> service.update(1, "t", "d")).isSameAs(failure);
        assertThatThrownBy(() -> service.delete(1)).isSameAs(failure);
    }
}
