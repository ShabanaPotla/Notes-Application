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

    // ---- REQ-005 (AD-02): idempotent create ----------------------------------------------------------------

    @Test
    void keyedCreateStoresNoteAndReportsCreated() {
        CreateResult result = service.create("key-1", "t", "d");

        assertThat(result.created()).isTrue();
        assertThat(result.note().title()).isEqualTo("t");
        assertThat(service.list()).containsExactly(result.note());
    }

    @Test
    void replayWithSameKeyAndContentReturnsTheSameNoteWithoutCreatingAnother() {
        CreateResult first = service.create("key-1", "t", "d");

        CreateResult replay = service.create("key-1", "t", "d");

        assertThat(replay.created()).isFalse();
        assertThat(replay.note()).isEqualTo(first.note());
        assertThat(service.list()).hasSize(1);
    }

    @Test
    void differentKeysCreateSeparateNotesEvenWithSameContent() {
        CreateResult a = service.create("key-a", "t", "d");
        CreateResult b = service.create("key-b", "t", "d");

        assertThat(a.created()).isTrue();
        assertThat(b.created()).isTrue();
        assertThat(a.note().id()).isNotEqualTo(b.note().id());
        assertThat(service.list()).hasSize(2);
    }

    @Test
    void sameKeyWithDifferentContentIsAConflictAndStoresNothing() {
        service.create("key-1", "t", "d");

        assertThatThrownBy(() -> service.create("key-1", "t", "changed"))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessageContaining("earlier attempt may already have been saved");
        assertThatThrownBy(() -> service.create("key-1", "other", "d"))
                .isInstanceOf(IdempotencyConflictException.class);
        assertThat(service.list()).hasSize(1);
    }

    @Test
    void createWithoutKeyUsesThePlainPathAndAlwaysCreates() {
        Note a = service.create("t", "d");
        Note b = service.create("t", "d");

        assertThat(a.id()).isNotEqualTo(b.id());
        assertThat(service.list()).hasSize(2);
    }

    @Test
    void replayAfterTheNoteWasEditedReturnsTheCurrentlyStoredNote() {
        CreateResult first = service.create("key-1", "t", "d");
        service.update(first.note().id(), "edited", "edited text");

        CreateResult replay = service.create("key-1", "t", "d");

        assertThat(replay.created()).isFalse();
        assertThat(replay.note()).isEqualTo(new Note(first.note().id(), "edited", "edited text"));
    }

    @Test
    void blankOrMissingKeyIsRejectedByTheKeyedCreate() {
        assertThatThrownBy(() -> service.create(null, "t", "d")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("  ", "t", "d")).isInstanceOf(IllegalArgumentException.class);
        assertThat(service.list()).isEmpty();
    }

    @Test
    void fingerprintIsLowercaseHexSha256AndSeparatesTitleFromDescription() {
        assertThat(NoteService.fingerprint("a", "b")).matches("[0-9a-f]{64}");
        assertThat(NoteService.fingerprint("a", "b")).isEqualTo(NoteService.fingerprint("a", "b"));
        assertThat(NoteService.fingerprint("ab", "c")).isNotEqualTo(NoteService.fingerprint("a", "bc"));
    }

    @Test
    void keyedCreateRepositoryFailureIsNotHidden() {
        IllegalStateException failure = new IllegalStateException("database down");
        repository.failWith(failure);

        assertThatThrownBy(() -> service.create("key-1", "t", "d")).isSameAs(failure);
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
