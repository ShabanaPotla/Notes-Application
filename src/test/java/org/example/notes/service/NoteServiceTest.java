package org.example.notes.service;

import org.example.notes.model.Note;
import org.example.notes.model.NoteSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Service rules on a hand-written fake repository (no database, no Spring, no Mockito). Covers REQ-002, REQ-005
 * (replay, conflict, fingerprint, D-17), REQ-006, REQ-008, REQ-014, REQ-017, REQ-020, REQ-023.
 */
class NoteServiceTest {

    private FakeNoteRepository repository;
    private NoteService service;

    @BeforeEach
    void setUp() {
        repository = new FakeNoteRepository();
        service = new NoteService(repository);
    }

    private static NoteSummary summary(Note note) {
        return new NoteSummary(note.id(), note.title());
    }

    @Test
    @DisplayName("REQ-002 REQ-005: keyed create stores the note and reports created")
    void keyedCreateStoresNoteAndReportsCreated() {
        CreateResult result = service.create("key-1", "t", "d");

        assertThat(result.created()).isTrue();
        assertThat(result.note().id()).isPositive();
        assertThat(result.note().title()).isEqualTo("t");
        assertThat(result.note().description()).isEqualTo("d");
        assertThat(service.list()).containsExactly(summary(result.note()));
    }

    @Test
    @DisplayName("REQ-006: the list is empty when nothing is stored")
    void listIsEmptyWhenNothingStored() {
        assertThat(service.list()).isEmpty();
    }

    @Test
    @DisplayName("REQ-006 REQ-007: the list holds summaries, newest first")
    void listReturnsSummariesNewestFirst() {
        Note a = service.create("key-a", "a", "1").note();
        Note b = service.create("key-b", "b", "2").note();

        assertThat(service.list()).containsExactly(summary(b), summary(a));
    }

    @Test
    @DisplayName("REQ-008: get returns the existing note")
    void getReturnsExistingNote() {
        Note stored = service.create("key-1", "a", "1").note();

        assertThat(service.get(stored.id())).isEqualTo(stored);
    }

    @Test
    @DisplayName("REQ-017: get of a missing note throws not found and the message has the id only")
    void getOfMissingNoteThrowsNotFound() {
        assertThatThrownBy(() -> service.get(42))
                .isInstanceOf(NoteNotFoundException.class)
                .hasMessage("Note 42 not found");
    }

    @Test
    @DisplayName("REQ-014: update replaces the note")
    void updateReplacesNote() {
        Note stored = service.create("key-1", "old", "old").note();

        Note updated = service.update(stored.id(), "new", "new text");

        assertThat(updated).isEqualTo(new Note(stored.id(), "new", "new text"));
        assertThat(service.get(stored.id())).isEqualTo(updated);
    }

    @Test
    @DisplayName("REQ-017: update of a missing note throws not found and changes nothing")
    void updateOfMissingNoteThrowsNotFound() {
        Note existing = service.create("key-1", "t", "d").note();

        assertThatThrownBy(() -> service.update(7, "t2", "d2"))
                .isInstanceOf(NoteNotFoundException.class)
                .hasMessage("Note 7 not found");

        assertThat(service.get(existing.id())).isEqualTo(existing);
        assertThat(service.list()).hasSize(1);
    }

    @Test
    @DisplayName("REQ-014: update does not change other notes")
    void updateDoesNotChangeOtherNotes() {
        Note target = service.create("key-1", "target", "x").note();
        Note other = service.create("key-2", "other", "y").note();

        service.update(target.id(), "changed", "z");

        assertThat(service.get(other.id())).isEqualTo(other);
    }

    @Test
    @DisplayName("REQ-020: delete removes the note")
    void deleteRemovesNote() {
        Note stored = service.create("key-1", "a", "1").note();

        service.delete(stored.id());

        assertThatThrownBy(() -> service.get(stored.id())).isInstanceOf(NoteNotFoundException.class);
        assertThat(service.list()).isEmpty();
    }

    @Test
    @DisplayName("REQ-023: delete of a missing note throws not found and changes nothing")
    void deleteOfMissingNoteThrowsNotFound() {
        Note existing = service.create("key-1", "t", "d").note();

        assertThatThrownBy(() -> service.delete(5)).isInstanceOf(NoteNotFoundException.class);

        assertThat(service.list()).containsExactly(summary(existing));
    }

    @Test
    @DisplayName("REQ-017: the not-found exception carries the id")
    void notFoundExceptionCarriesTheId() {
        assertThatThrownBy(() -> service.get(99))
                .isInstanceOfSatisfying(NoteNotFoundException.class, e -> assertThat(e.getId()).isEqualTo(99));
    }

    // ---- REQ-005: idempotent create --------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-005: same key and same content returns the stored note without creating another")
    void replayWithSameKeyAndContentReturnsTheSameNoteWithoutCreatingAnother() {
        CreateResult first = service.create("key-1", "t", "d");

        CreateResult replay = service.create("key-1", "t", "d");

        assertThat(replay.created()).isFalse();
        assertThat(replay.note()).isEqualTo(first.note());
        assertThat(service.list()).hasSize(1);
    }

    @Test
    @DisplayName("REQ-005 Q-003: different keys create separate notes even with the same content")
    void differentKeysCreateSeparateNotesEvenWithSameContent() {
        CreateResult a = service.create("key-a", "t", "d");
        CreateResult b = service.create("key-b", "t", "d");

        assertThat(a.created()).isTrue();
        assertThat(b.created()).isTrue();
        assertThat(a.note().id()).isNotEqualTo(b.note().id());
        assertThat(service.list()).hasSize(2);
    }

    @Test
    @DisplayName("REQ-005: same key with different content is a conflict and stores nothing")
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
    @DisplayName("REQ-005 D-17: the formerly colliding pair under the same key is a conflict, not a replay")
    void formerlyCollidingPairUnderTheSameKeyIsAConflict() {
        service.create("key-1", "a\u0000b", "c");

        assertThatThrownBy(() -> service.create("key-1", "a", "b\u0000c"))
                .isInstanceOf(IdempotencyConflictException.class);
        assertThat(service.list()).hasSize(1);
    }

    @Test
    @DisplayName("REQ-005: the conflict message carries no note text")
    void conflictMessageCarriesNoNoteText() {
        service.create("key-1", "SENTINEL-TITLE", "SENTINEL-TEXT");

        assertThatThrownBy(() -> service.create("key-1", "SENTINEL-TITLE", "other"))
                .isInstanceOf(IdempotencyConflictException.class)
                .message().doesNotContain("SENTINEL");
    }

    @Test
    @DisplayName("REQ-005 REQ-014: a replay after the note was edited returns the currently stored note")
    void replayAfterTheNoteWasEditedReturnsTheCurrentlyStoredNote() {
        CreateResult first = service.create("key-1", "t", "d");
        service.update(first.note().id(), "edited", "edited text");

        CreateResult replay = service.create("key-1", "t", "d");

        assertThat(replay.created()).isFalse();
        assertThat(replay.note()).isEqualTo(new Note(first.note().id(), "edited", "edited text"));
    }

    @Test
    @DisplayName("REQ-005 D-4: a blank or missing key is rejected and nothing is stored")
    void blankOrMissingKeyIsRejectedByTheKeyedCreate() {
        assertThatThrownBy(() -> service.create(null, "t", "d")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create("  ", "t", "d")).isInstanceOf(IllegalArgumentException.class);
        assertThat(service.list()).isEmpty();
    }

    // ---- D-17: fingerprint ---------------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-005 D-17: the fingerprint is deterministic, 64 lowercase hex characters")
    void fingerprintIsDeterministicLowercaseHex() {
        assertThat(NoteService.fingerprint("a", "b")).matches("[0-9a-f]{64}");
        assertThat(NoteService.fingerprint("a", "b")).isEqualTo(NoteService.fingerprint("a", "b"));
    }

    @Test
    @DisplayName("REQ-005 D-17: a NUL character moved between title and description changes the fingerprint")
    void fingerprintSeparatesFieldsWhenAValueContainsNul() {
        assertThat(NoteService.fingerprint("a\u0000b", "c")).isNotEqualTo(NoteService.fingerprint("a", "b\u0000c"));
    }

    @Test
    @DisplayName("REQ-005 D-17: moving text across the field boundary changes the fingerprint")
    void fingerprintSeparatesTitleFromDescription() {
        assertThat(NoteService.fingerprint("ab", "")).isNotEqualTo(NoteService.fingerprint("a", "b"));
        assertThat(NoteService.fingerprint("ab", "c")).isNotEqualTo(NoteService.fingerprint("a", "bc"));
    }

    @Test
    @DisplayName("REQ-005 D-17: two different lone surrogates give different fingerprints")
    void fingerprintDistinguishesDifferentLoneSurrogates() {
        assertThat(NoteService.fingerprint("\uD800", "d")).isNotEqualTo(NoteService.fingerprint("\uD801", "d"));
        assertThat(NoteService.fingerprint("t", "\uDC00")).isNotEqualTo(NoteService.fingerprint("t", "\uDC01"));
    }

    // ---- Error propagation (REQ-031) -----------------------------------------------------------------------

    @Test
    @DisplayName("REQ-031: a repository failure is not hidden on any operation")
    void repositoryFailureIsNotHidden() {
        IllegalStateException failure = new IllegalStateException("database down");
        repository.failWith(failure);

        assertThatThrownBy(() -> service.list()).isSameAs(failure);
        assertThatThrownBy(() -> service.create("key-1", "t", "d")).isSameAs(failure);
        assertThatThrownBy(() -> service.get(1)).isSameAs(failure);
        assertThatThrownBy(() -> service.update(1, "t", "d")).isSameAs(failure);
        assertThatThrownBy(() -> service.delete(1)).isSameAs(failure);
    }
}
