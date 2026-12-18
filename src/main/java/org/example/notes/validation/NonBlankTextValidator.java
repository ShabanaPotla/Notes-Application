package org.example.notes.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Valid when at least one code point is not blank (REQ-024, REQ-025, BR-001, BR-002, D-16).
 *
 * <p>A code point is blank when it is whitespace ({@link Character#isWhitespace(int)}), a Unicode space separator
 * ({@link Character#isSpaceChar(int)}, for example NBSP and U+2003), a format character (Unicode Cf, for example
 * U+200B, U+FEFF, U+00AD) or an ISO control character (Unicode Cc, for example U+0000). Blank code points are still
 * allowed inside a value that also has visible content.
 *
 * <p>Known limitation (C-6, DR-018): the test is by character category, not by rendering. Letter, mark, symbol,
 * surrogate and unassigned code points count as content, even when they render invisibly. For example U+3164 (Hangul
 * filler, a letter) and U+FE0F (variation selector-16, a nonspacing mark) alone pass this validator.
 */
public class NonBlankTextValidator implements ConstraintValidator<NonBlankText, CharSequence> {

    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        if (value == null) {
            return false;
        }
        return value.codePoints().anyMatch(cp -> !isBlank(cp));
    }

    private static boolean isBlank(int codePoint) {
        return Character.isWhitespace(codePoint)
                || Character.isSpaceChar(codePoint)
                || Character.getType(codePoint) == Character.FORMAT
                || Character.isISOControl(codePoint);
    }
}
