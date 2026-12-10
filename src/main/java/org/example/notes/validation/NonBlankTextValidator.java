package org.example.notes.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Valid when at least one code point is neither whitespace nor a Unicode space separator (NBSP, U+2003, ...). */
public class NonBlankTextValidator implements ConstraintValidator<NonBlankText, CharSequence> {

    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        if (value == null) {
            return false;
        }
        return value.codePoints().anyMatch(cp -> !Character.isWhitespace(cp) && !Character.isSpaceChar(cp));
    }
}
