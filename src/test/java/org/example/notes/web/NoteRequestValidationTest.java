package org.example.notes.web;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** REQ-006, BR-001..BR-004, AD-12, AD-17. Plain Bean Validation, no Spring context. */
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
    void validRequestHasNoViolations() {
        assertThat(validator.validate(new NoteRequest("Title", "Description"))).isEmpty();
    }

    @Test
    void nullTitleIsRejected() {
        assertThat(invalidFields(new NoteRequest(null, "d"))).containsExactly("title");
    }

    @Test
    void nullDescriptionIsRejected() {
        assertThat(invalidFields(new NoteRequest("t", null))).containsExactly("description");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t", "\n", "\r\n", " \t\n ", " ", "  ", " ", "　",
            " ", " "})
    void blankTitleIsRejected(String blank) {
        assertThat(invalidFields(new NoteRequest(blank, "d"))).containsExactly("title");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t", "\n", "\r\n", " \t\n ", " ", "  ", " ", "　",
            " ", " "})
    void blankDescriptionIsRejected(String blank) {
        assertThat(invalidFields(new NoteRequest("t", blank))).containsExactly("description");
    }

    @Test
    void valueWithSurroundingBlanksButRealContentIsAccepted() {
        assertThat(validator.validate(new NoteRequest("  hello  ", " text "))).isEmpty();
    }

    @Test
    void titleOfExactly100CharactersIsAccepted() {
        assertThat(validator.validate(new NoteRequest("a".repeat(100), "d"))).isEmpty();
    }

    @Test
    void titleOf101CharactersIsRejected() {
        NoteRequest request = new NoteRequest("a".repeat(101), "d");

        assertThat(invalidFields(request)).containsExactly("title");
        assertThat(messageOf(request, "title")).isEqualTo("title must be at most 100 characters");
    }

    @Test
    void trailingSpaceCountsTowardTheTitleLimit() {
        assertThat(invalidFields(new NoteRequest("a".repeat(100) + " ", "d"))).containsExactly("title");
    }

    @Test
    void descriptionOfExactly1000CharactersIsAccepted() {
        assertThat(validator.validate(new NoteRequest("t", "d".repeat(1000)))).isEmpty();
    }

    @Test
    void descriptionOf1001CharactersIsRejected() {
        NoteRequest request = new NoteRequest("t", "d".repeat(1001));

        assertThat(invalidFields(request)).containsExactly("description");
        assertThat(messageOf(request, "description")).isEqualTo("description must be at most 1000 characters");
    }

    @Test
    void supplementaryCharacterCountsAsTwoUtf16Units() {
        String emoji = "😀";

        assertThat(validator.validate(new NoteRequest("a".repeat(98) + emoji, "d"))).isEmpty();
        assertThat(invalidFields(new NoteRequest("a".repeat(99) + emoji, "d"))).containsExactly("title");
    }

    @Test
    void blankMessagesNameTheField() {
        NoteRequest request = new NoteRequest(" ", " ");

        assertThat(messageOf(request, "title")).isEqualTo("title must not be blank");
        assertThat(messageOf(request, "description")).isEqualTo("description must not be blank");
    }

    @Test
    void bothFieldsInvalidGivesTwoViolations() {
        assertThat(validator.validate(new NoteRequest(null, ""))).hasSize(2);
        assertThat(invalidFields(new NoteRequest(null, ""))).containsExactlyInAnyOrder("title", "description");
    }
}
