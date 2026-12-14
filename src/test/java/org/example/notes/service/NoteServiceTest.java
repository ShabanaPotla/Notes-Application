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
        assertThat(service.list()).isEmpty();
    }

    @Test
    void listReturnsStoredNotesNewestFirst() {
        Note a = service.create("a", "1");
        Note b = service.create("b", "2");

        assertThat(service.list()).containsExactly(b, a);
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

        assertThat(updated).isEqualTo(new Note(stored.id(), "new", "new text"));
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
        assertThat(service.list()).isEmpty();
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

        assertThatThrownBy(() -> service.list()).isSameAs(failure);
        assertThatThrownBy(() -> service.create("t", "d")).isSameAs(failure);
        assertThatThrownBy(() -> service.get(1)).isSameAs(failure);
        assertThatThrownBy(() -> service.update(1, "t", "d")).isSameAs(failure);
        assertThatThrownBy(() -> service.delete(1)).isSameAs(failure);
    }
}
