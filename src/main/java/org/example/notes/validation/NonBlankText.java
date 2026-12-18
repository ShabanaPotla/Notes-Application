package org.example.notes.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fails null, empty and values in which every code point is blank: whitespace, a Unicode space separator, a format
 * character (Cf) or an ISO control character (Cc). Does not trim (REQ-024, REQ-025, BR-001, BR-002, Q-011, D-16).
 */
@Documented
@Constraint(validatedBy = NonBlankTextValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NonBlankText {
    String message() default "must not be blank";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
