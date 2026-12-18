package org.example.notes.web;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plain Bean Validation, no Spring context. Covers REQ-024 (missing), REQ-025 (blank), REQ-026 (message names the
 * field), BR-001, BR-002, Q-004 (length limits), Q-011 (no trimming) and D-16 (invisible-only values are blank).
 */
class NoteRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    private static Set<String> invalidFields(NoteRequest request) {
        return validator.validate(request).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    private static String messageOf(NoteRequest request, String field) {
        return validator.validate(request).stream()
                .filter(v -> v.getPropertyPath().toString().equals(field))
                .map(ConstraintViolation::getMessage)
                .findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("REQ-001 REQ-024: a valid request has no violations")
    void validRequestHasNoViolations() {
        assertThat(validator.validate(new NoteRequest("Title", "Description"))).isEmpty();
    }

    @Test
    @DisplayName("REQ-024: null title is rejected under the field name title")
    void nullTitleIsRejected() {
        assertThat(invalidFields(new NoteRequest(null, "d"))).containsExactly("title");
    }

    @Test
    @DisplayName("REQ-024: null description is rejected under the field name description")
    void nullDescriptionIsRejected() {
        assertThat(invalidFields(new NoteRequest("t", null))).containsExactly("description");
    }

    // Empty, spaces, tab, line breaks, NBSP (U+00A0), U+2003 EM SPACE, U+3000 ideographic space, U+2028.
    @ParameterizedTest(name = "REQ-025 BR-001: blank title [{index}] is rejected")
    @ValueSource(strings = {"", " ", "   ", "\t", "\n", "\r\n", " \t\n ", "\u00a0", "\u00a0\u00a0", "\u2003",
            "\u3000", "\u2028", "\u2003\u00a0 \t"})
    void blankTitleIsRejected(String blank) {
        assertThat(invalidFields(new NoteRequest(blank, "d"))).containsExactly("title");
    }

    @ParameterizedTest(name = "REQ-025 BR-002: blank description [{index}] is rejected")
    @ValueSource(strings = {"", " ", "   ", "\t", "\n", "\r\n", " \t\n ", "\u00a0", "\u00a0\u00a0", "\u2003",
            "\u3000", "\u2028", "\u2003\u00a0 \t"})
    void blankDescriptionIsRejected(String blank) {
        assertThat(invalidFields(new NoteRequest("t", blank))).containsExactly("description");
    }

    // D-16 option (a): U+200B zero width space, U+FEFF BOM, U+0000 NUL, U+00AD soft hyphen, mixed invisibles.
    @ParameterizedTest(name = "REQ-025 D-16: invisible-only title [{index}] is rejected")
    @ValueSource(strings = {"\u200b", "\ufeff", "\u0000", "\u00ad", "\u200b\u00a0\t", "\u200b\u200b\u200b",
            "\u2060", "\u200d"})
    void invisibleOnlyTitleIsRejected(String invisible) {
        assertThat(invalidFields(new NoteRequest(invisible, "d"))).containsExactly("title");
    }

    @ParameterizedTest(name = "REQ-025 D-16: invisible-only description [{index}] is rejected")
    @ValueSource(strings = {"\u200b", "\ufeff", "\u0000", "\u00ad", "\u200b\u00a0\t", "\u200b\u200b\u200b",
            "\u2060", "\u200d"})
    void invisibleOnlyDescriptionIsRejected(String invisible) {
        assertThat(invalidFields(new NoteRequest("t", invisible))).containsExactly("description");
    }

    @Test
    @DisplayName("REQ-025 Q-011: surrounding blanks around real content are accepted and not trimmed")
    void valueWithSurroundingBlanksButRealContentIsAccepted() {
        assertThat(validator.validate(new NoteRequest("  hello  ", " text "))).isEmpty();
    }

    @Test
    @DisplayName("REQ-025 D-16: content next to a zero width space passes")
    void contentNextToZeroWidthSpaceIsAccepted() {
        assertThat(validator.validate(new NoteRequest("a\u200b", "\u200bb"))).isEmpty();
    }

    @Test
    @DisplayName("REQ-025 Q-011: line breaks inside a description are accepted")
    void innerLineBreaksAreAccepted() {
        assertThat(validator.validate(new NoteRequest("t", "line one\nline two\r\n\r\nline four"))).isEmpty();
    }

    @Test
    @DisplayName("REQ-025 D-16: an emoji ZWJ sequence passes")
    void emojiZwjSequenceIsAccepted() {
        // Man, ZWJ, woman, ZWJ, girl (ZWJ is a format character inside visible content).
        String family = "\ud83d\udc68\u200d\ud83d\udc69\u200d\ud83d\udc67";

        assertThat(validator.validate(new NoteRequest(family, family))).isEmpty();
    }

    @Test
    @DisplayName("REQ-025 C-6 documenting case: U+FE0F alone passes (limitation, not a promise)")
    void variationSelectorAloneIsAcceptedAsDocumentedLimitation() {
        // U+FE0F is a nonspacing mark (Mn), not whitespace, Cf or Cc, so it counts as content (DR-018).
        assertThat(validator.validate(new NoteRequest("\ufe0f", "\ufe0f"))).isEmpty();
    }

    @Test
    @DisplayName("Q-004: title of exactly 100 characters is accepted")
    void titleOfExactly100CharactersIsAccepted() {
        assertThat(validator.validate(new NoteRequest("a".repeat(100), "d"))).isEmpty();
    }

    @Test
    @DisplayName("Q-004 REQ-026: title of 101 characters is rejected with a message")
    void titleOf101CharactersIsRejected() {
        NoteRequest request = new NoteRequest("a".repeat(101), "d");

        assertThat(invalidFields(request)).containsExactly("title");
        assertThat(messageOf(request, "title")).isEqualTo("title must be at most 100 characters");
    }

    @Test
    @DisplayName("Q-004 Q-011: a trailing space counts toward the title limit (not trimmed)")
    void trailingSpaceCountsTowardTheTitleLimit() {
        assertThat(invalidFields(new NoteRequest("a".repeat(100) + " ", "d"))).containsExactly("title");
    }

    @Test
    @DisplayName("Q-004: description of exactly 1000 characters is accepted")
    void descriptionOfExactly1000CharactersIsAccepted() {
        assertThat(validator.validate(new NoteRequest("t", "d".repeat(1000)))).isEmpty();
    }

    @Test
    @DisplayName("Q-004 REQ-026: description of 1001 characters is rejected with a message")
    void descriptionOf1001CharactersIsRejected() {
        NoteRequest request = new NoteRequest("t", "d".repeat(1001));

        assertThat(invalidFields(request)).containsExactly("description");
        assertThat(messageOf(request, "description")).isEqualTo("description must be at most 1000 characters");
    }

    @Test
    @DisplayName("Q-004: a supplementary character counts as two UTF-16 code units")
    void supplementaryCharacterCountsAsTwoUtf16Units() {
        String emoji = "\ud83d\ude00";

        assertThat(validator.validate(new NoteRequest("a".repeat(98) + emoji, "d"))).isEmpty();
        assertThat(invalidFields(new NoteRequest("a".repeat(99) + emoji, "d"))).containsExactly("title");
    }

    @Test
    @DisplayName("REQ-026: blank messages name the field")
    void blankMessagesNameTheField() {
        NoteRequest request = new NoteRequest(" ", " ");

        assertThat(messageOf(request, "title")).isEqualTo("title must not be blank");
        assertThat(messageOf(request, "description")).isEqualTo("description must not be blank");
    }

    @Test
    @DisplayName("REQ-026: both fields invalid gives one violation per field")
    void bothFieldsInvalidGivesTwoViolations() {
        assertThat(validator.validate(new NoteRequest(null, ""))).hasSize(2);
        assertThat(invalidFields(new NoteRequest(null, ""))).containsExactlyInAnyOrder("title", "description");
    }
}
