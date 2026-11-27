package org.example.notes.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.example.notes.model.NoteInput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NoteValidatorTest {

    private static final String EMOJI = "😀";

    private final NoteValidator validator = new NoteValidator();

    @Test
    void validInputIsAcceptedAndTrimmed() {
        NoteInput input = validator.validate("  Title \n", "\t Body text  ");

        assertEquals("Title", input.title());
        assertEquals("Body text", input.description());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t\n", " ", "　  "})
    void emptyOrWhitespaceTitleIsRejected(String title) {
        ValidationException e = assertThrows(ValidationException.class, () -> validator.validate(title, "ok"));

        assertEquals(java.util.Set.of("title"), e.fields().keySet());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t\n", " ", "　  "})
    void emptyOrWhitespaceDescriptionIsRejected(String description) {
        ValidationException e = assertThrows(ValidationException.class, () -> validator.validate("ok", description));

        assertEquals(java.util.Set.of("description"), e.fields().keySet());
    }

    @Test
    void nullFieldsAreTreatedAsMissing() {
        ValidationException titleMissing =
                assertThrows(ValidationException.class, () -> validator.validate(null, "ok"));
        ValidationException descriptionMissing =
                assertThrows(ValidationException.class, () -> validator.validate("ok", null));

        assertEquals(java.util.Set.of("title"), titleMissing.fields().keySet());
        assertEquals(java.util.Set.of("description"), descriptionMissing.fields().keySet());
    }

    @Test
    void bothInvalidFieldsAreReported() {
        ValidationException e = assertThrows(ValidationException.class, () -> validator.validate("", null));

        assertEquals(java.util.Set.of("title", "description"), e.fields().keySet());
        assertEquals("Title is required.", e.fields().get("title"));
        assertEquals("Description is required.", e.fields().get("description"));
    }

    @Test
    void exactLimitsAreAcceptedAndOneOverIsRejected() {
        validator.validate("a".repeat(100), "b".repeat(2000));

        ValidationException title =
                assertThrows(ValidationException.class, () -> validator.validate("a".repeat(101), "ok"));
        ValidationException description =
                assertThrows(ValidationException.class, () -> validator.validate("ok", "b".repeat(2001)));

        assertEquals(java.util.Set.of("title"), title.fields().keySet());
        assertEquals(java.util.Set.of("description"), description.fields().keySet());
    }

    @Test
    void limitAppliesToTrimmedValue() {
        NoteInput input = validator.validate("  " + "a".repeat(100) + "  ", "  " + "b".repeat(2000) + "  ");

        assertEquals(100, input.title().length());
        assertEquals(2000, input.description().length());
    }

    @Test
    void emojiAreCountedAsCodePointsNotUtf16Units() {
        String title = EMOJI.repeat(100);
        String description = EMOJI.repeat(2000);
        assertEquals(200, title.length());
        assertEquals(4000, description.length());

        NoteInput input = validator.validate(title, description);

        assertEquals(title, input.title());
        assertEquals(description, input.description());
    }

    @Test
    void oneEmojiOverTheLimitIsRejectedWithFieldNamed() {
        ValidationException title =
                assertThrows(ValidationException.class, () -> validator.validate(EMOJI.repeat(101), "ok"));
        ValidationException description =
                assertThrows(ValidationException.class, () -> validator.validate("ok", EMOJI.repeat(2001)));

        assertTrue(title.fields().containsKey("title"));
        assertFalse(title.fields().containsKey("description"));
        assertTrue(description.fields().containsKey("description"));
        assertFalse(description.fields().containsKey("title"));
    }
}
