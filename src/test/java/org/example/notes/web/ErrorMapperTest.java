package org.example.notes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.example.notes.model.ConflictException;
import org.example.notes.model.NotFoundException;
import org.example.notes.model.ServiceBusyException;
import org.example.notes.persistence.PersistenceException;
import org.example.notes.validation.ValidationException;
import org.junit.jupiter.api.Test;

class ErrorMapperTest {

    private final ErrorMapper mapper = new ErrorMapper(new Json());

    @Test
    void validationMapsTo400WithFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("title", "Title is required.");

        ErrorMapper.ErrorResponse response = mapper.map(new ValidationException(fields));

        assertEquals(400, response.status());
        assertEquals("{\"error\":{\"code\":\"VALIDATION_FAILED\",\"message\":\"Please correct the highlighted fields.\","
                + "\"fields\":{\"title\":\"Title is required.\"}}}", response.body());
    }

    @Test
    void domainExceptionsMapToTheirStatus() {
        assertEquals(400, mapper.map(new MalformedRequestException("x")).status());
        assertTrue(mapper.map(new MalformedRequestException("x")).body().contains("MALFORMED_REQUEST"));
        ErrorMapper.ErrorResponse notFound = mapper.map(new NotFoundException("anything"));
        assertEquals(404, notFound.status());
        assertTrue(notFound.body().contains("\"message\":\"Note not found.\""));
        assertEquals(409, mapper.map(new ConflictException("x")).status());
        assertTrue(mapper.map(new ConflictException("x")).body().contains("IDEMPOTENCY_KEY_REUSED"));
        assertEquals(503, mapper.map(new ServiceBusyException("x", null)).status());
        assertTrue(mapper.map(new ServiceBusyException("x", null)).body().contains("SERVICE_BUSY"));
    }

    @Test
    void requestRejectionsKeepTheirStatusCodeAndAllowHeader() {
        ErrorMapper.ErrorResponse forbidden =
                mapper.map(new RequestRejectedException(403, "FORBIDDEN_ORIGIN", "no"));
        ErrorMapper.ErrorResponse notAllowed =
                mapper.map(new RequestRejectedException(405, "METHOD_NOT_ALLOWED", "no", "GET, POST"));

        assertEquals(403, forbidden.status());
        assertNull(forbidden.allow());
        assertEquals(405, notAllowed.status());
        assertEquals("GET, POST", notAllowed.allow());
        assertEquals(413, mapper.map(new RequestRejectedException(413, "PAYLOAD_TOO_LARGE", "x")).status());
        assertEquals(415, mapper.map(new RequestRejectedException(415, "UNSUPPORTED_MEDIA_TYPE", "x")).status());
    }

    @Test
    void unexpectedErrorsGiveGeneric500WithoutLeakingDetails() {
        SQLException sql = new SQLException("Value too long: 'SECRET NOTE CONTENT'");
        ErrorMapper.ErrorResponse response =
                mapper.map(new PersistenceException("db failed for SECRET NOTE CONTENT", sql));

        assertEquals(500, response.status());
        assertEquals("{\"error\":{\"code\":\"INTERNAL_ERROR\",\"message\":\"An unexpected error occurred.\"}}",
                response.body());
        assertFalse(response.body().contains("SECRET"));
        assertFalse(response.body().contains("at org."));
        assertEquals(500, mapper.map(new IllegalStateException("boom")).status());
    }

    @Test
    void securityHeaderValuesMatchTheArchitecture() {
        assertEquals("default-src 'self'; script-src 'self'; object-src 'none'; frame-ancestors 'none'; "
                + "base-uri 'none'; form-action 'self'", SecurityHeaders.CSP);
    }
}
