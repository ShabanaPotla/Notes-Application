package org.example.notes.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;
import java.util.Set;

/**
 * Rejects every {@code id} path variable that is not a plain decimal positive whole number (REQ-004.1, .2).
 *
 * <p>Applies only to GET, PUT and DELETE and does nothing when the template variable {@code id} is absent.
 * Only ASCII digits are accepted, so hex, octal, signed and whitespace-padded forms are rejected here and
 * never reach Spring's own conversion; leading zeros are read as plain decimal ("007" is 7).
 *
 * <p>Error precedence (REQ-004.5), because interceptors run before argument resolution:
 * (1) invalid id gives 400, (2) malformed or invalid body gives 400, (3) missing note gives 404.
 */
public class PathIdInterceptor implements HandlerInterceptor {

    static final String INVALID_ID_MESSAGE = "Id must be a positive whole number";

    private static final Set<String> CHECKED_METHODS = Set.of("GET", "PUT", "DELETE");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!CHECKED_METHODS.contains(request.getMethod())) {
            return true;
        }
        @SuppressWarnings("unchecked")
        Map<String, String> variables =
                (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        String id = variables == null ? null : variables.get("id");
        if (id == null) {
            return true;
        }
        if (!isPositiveDecimal(id)) {
            throw new InvalidIdException(INVALID_ID_MESSAGE);
        }
        return true;
    }

    private static boolean isPositiveDecimal(String id) {
        if (!id.matches("[0-9]+")) {
            return false;
        }
        try {
            return Long.parseLong(id) > 0;
        } catch (NumberFormatException overflow) {
            return false;
        }
    }
}
