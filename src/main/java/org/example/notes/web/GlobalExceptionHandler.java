package org.example.notes.web;

import org.example.notes.service.IdempotencyConflictException;
import org.example.notes.service.NoteNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.sql.SQLException;
import java.util.List;

/**
 * Maps every exception to the single {@link ApiError} JSON shape (REQ-017, REQ-023, REQ-026, REQ-031). Internal detail
 * is never returned.
 *
 * <p>Logging policy (D-18): no request bodies and no note text are logged. Handled client errors (400, 404, 405, 409,
 * 415) are not logged. A 5xx mapped by Spring itself is logged by class names only. A database failure is logged by class names, SQL state and vendor code only, never by message
 * or stack trace (H2 messages can contain the SQL and the offending values). Other unexpected exceptions are logged
 * with their stack trace; the application's own exception messages carry ids only.
 *
 * <p>There is no special mapping for database integrity violations (D-15): validation runs first, so a violation that
 * escapes is a defect and surfaces as a 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    static final String UNREADABLE_BODY = "Request body is missing or not valid JSON";

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        if (statusCode.is5xxServerError()) {
            // A server-side failure that Spring maps itself (for example an unwritable response) must leave a trace.
            logFrameworkFailure(ex);
        }
        return build(statusCode, messageFor(statusCode), List.of(), headers);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        List<ApiError.FieldError> fields = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ApiError.FieldError(fe.getField(), fe.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, "Validation failed", fields, new HttpHeaders());
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        return build(HttpStatus.BAD_REQUEST, UNREADABLE_BODY, List.of(), new HttpHeaders());
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
                                                                           HttpHeaders headers,
                                                                           HttpStatusCode status,
                                                                           WebRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Validation failed", List.of(), new HttpHeaders());
    }

    @ExceptionHandler(NoteNotFoundException.class)
    ResponseEntity<Object> handleNotFound(NoteNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), List.of(), new HttpHeaders());
    }

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    ResponseEntity<Object> handleInvalidKey(InvalidIdempotencyKeyException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), List.of(), new HttpHeaders());
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    ResponseEntity<Object> handleKeyConflict(IdempotencyConflictException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), List.of(), new HttpHeaders());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex) {
        SQLException sql = findSqlException(ex);
        if (ex instanceof DataAccessException || sql != null) {
            logDatabaseFailure(ex, sql);
        } else {
            LOG.error("Unexpected error", ex);
        }
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", List.of(), new HttpHeaders());
    }

    /** Class names only: never the message, the body or the stack trace (D-18, CR-004). */
    private static void logFrameworkFailure(Exception ex) {
        LOG.error("Server error handled by the framework: {} (root cause {})",
                ex.getClass().getName(), rootCause(ex).getClass().getName());
    }

    /** Class names, SQL state and vendor code only: never the message, never the stack trace (D-18). */
    private static void logDatabaseFailure(Exception ex, SQLException sql) {
        LOG.error("Database failure: {} (root cause {}, SQL state {}, vendor code {})",
                ex.getClass().getName(),
                rootCause(ex).getClass().getName(),
                sql == null ? "n/a" : sql.getSQLState(),
                sql == null ? "n/a" : sql.getErrorCode());
    }

    private static SQLException findSqlException(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof SQLException sql) {
                return sql;
            }
        }
        return null;
    }

    private static Throwable rootCause(Throwable ex) {
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root;
    }

    private static String messageFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "Bad request";
            case 404 -> "Resource not found";
            case 405 -> "Method not allowed";
            case 406 -> "Not acceptable";
            case 415 -> "Unsupported media type";
            default -> status.is5xxServerError() ? "Internal server error" : "Request failed";
        };
    }

    private static ResponseEntity<Object> build(HttpStatusCode status, String message,
                                                List<ApiError.FieldError> fields, HttpHeaders headers) {
        String reason = status instanceof HttpStatus hs ? hs.getReasonPhrase() : String.valueOf(status.value());
        ApiError body = new ApiError(status.value(), reason, message, fields);
        return ResponseEntity.status(status).headers(headers).contentType(MediaType.APPLICATION_JSON).body(body);
    }
}
