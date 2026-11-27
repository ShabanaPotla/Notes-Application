package org.example.notes.validation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Input validation failed; carries one message per invalid field. */
public class ValidationException extends RuntimeException {
    private final Map<String, String> fields;

    public ValidationException(Map<String, String> fields) {
        super("Validation failed for: " + String.join(", ", fields.keySet()));
        this.fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    public Map<String, String> fields() {
        return fields;
    }
}
