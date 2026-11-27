package org.example.notes.validation;

import java.util.LinkedHashMap;
import java.util.Map;
import org.example.notes.config.AppConfig;
import org.example.notes.model.NoteInput;

/**
 * Validates and trims note input. Both fields are mandatory. Lengths are counted in Unicode code
 * points on the trimmed value, never in UTF-16 units.
 */
public class NoteValidator {

    public static final String TITLE = "title";
    public static final String DESCRIPTION = "description";

    /**
     * @param title       raw title, may be null
     * @param description raw description, may be null
     * @return trimmed input
     * @throws ValidationException naming every invalid field
     */
    public NoteInput validate(String title, String description) {
        Map<String, String> errors = new LinkedHashMap<>();
        String cleanTitle = check(title, "Title", AppConfig.MAX_TITLE_CODE_POINTS, TITLE, errors);
        String cleanDescription =
                check(description, "Description", AppConfig.MAX_DESCRIPTION_CODE_POINTS, DESCRIPTION, errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        return new NoteInput(cleanTitle, cleanDescription);
    }

    private static String check(String value, String label, int max, String field, Map<String, String> errors) {
        if (value == null || value.isBlank()) {
            errors.put(field, label + " is required.");
            return null;
        }
        String trimmed = value.strip();
        if (trimmed.codePointCount(0, trimmed.length()) > max) {
            errors.put(field, label + " must be at most " + max + " characters.");
            return null;
        }
        return trimmed;
    }
}
