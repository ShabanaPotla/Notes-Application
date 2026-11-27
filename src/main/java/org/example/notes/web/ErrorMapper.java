package org.example.notes.web;

import java.util.Arrays;
import java.util.stream.Collectors;
import org.example.notes.model.ConflictException;
import org.example.notes.model.NotFoundException;
import org.example.notes.model.ServiceBusyException;
import org.example.notes.validation.ValidationException;

/** Maps exceptions to the single error envelope and HTTP status. */
public class ErrorMapper {

    /** An HTTP error: status, JSON body and optional Allow header. */
    public record ErrorResponse(int status, String body, String allow) {
    }

    private static final System.Logger LOG = System.getLogger(ErrorMapper.class.getName());

    private final Json json;

    public ErrorMapper(Json json) {
        this.json = json;
    }

    public ErrorResponse map(Throwable error) {
        if (error instanceof ValidationException e) {
            return new ErrorResponse(400,
                    json.errorJson("VALIDATION_FAILED", "Please correct the highlighted fields.", e.fields()), null);
        }
        if (error instanceof MalformedRequestException) {
            return simple(400, "MALFORMED_REQUEST", "The request body is not valid.");
        }
        if (error instanceof NotFoundException) {
            return simple(404, "NOT_FOUND", "Note not found.");
        }
        if (error instanceof ConflictException) {
            return simple(409, "IDEMPOTENCY_KEY_REUSED",
                    "This idempotency key was already used with different content.");
        }
        if (error instanceof ServiceBusyException) {
            return simple(503, "SERVICE_BUSY", "The server is busy, please try again.");
        }
        if (error instanceof RequestRejectedException e) {
            return new ErrorResponse(e.status(), json.errorJson(e.code(), e.getMessage(), null), e.allow());
        }
        logUnexpected(error);
        return simple(500, "INTERNAL_ERROR", "An unexpected error occurred.");
    }

    private ErrorResponse simple(int status, String code, String message) {
        return new ErrorResponse(status, json.errorJson(code, message, null), null);
    }

    /** Logs the exception type and top frames only: messages may contain note content. */
    private static void logUnexpected(Throwable error) {
        String frames = Arrays.stream(error.getStackTrace())
                .limit(6)
                .map(StackTraceElement::toString)
                .collect(Collectors.joining(" <- "));
        LOG.log(System.Logger.Level.ERROR, "Unexpected error {0} at {1}", error.getClass().getName(), frames);
    }
}
