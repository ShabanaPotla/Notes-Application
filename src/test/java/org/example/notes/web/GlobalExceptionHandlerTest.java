package org.example.notes.web;

import org.example.notes.model.Note;
import org.example.notes.model.NoteSummary;
import org.example.notes.service.IdempotencyConflictException;
import org.example.notes.service.NoteNotFoundException;
import org.example.notes.service.NoteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Every error has the single ApiError JSON shape (REQ-026, REQ-031), and the logging policy of D-18 holds. Web slice
 * with a mocked service and log capture. Log assertions use the absence of a sentinel and the presence of a class
 * name only (C-6, DR-020); no assertion says that nothing was logged.
 */
@WebMvcTest(NoteController.class)
@Import(LocalMockMvcConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private static final String VALID_BODY = "{\"title\":\"Title\",\"description\":\"Text\"}";
    private static final String SENTINEL = "SENTINEL-NOTE-TEXT-7f3a9c";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private NoteService service;

    private static ResultActions expectApiError(ResultActions result, int status, String error) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    // ---- Error shape per status ------------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-031: 400 validation failure has the ApiError shape with a field error per failing field")
    void validationFailureReturns400WithFieldErrors() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content("{}")), 400, "Bad Request")
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2))
                .andExpect(jsonPath("$.fieldErrors[?(@.field=='title')].message").value("title must not be blank"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field=='description')].message")
                        .value("description must not be blank"));
    }

    @Test
    @DisplayName("REQ-026: a blank field is reported under its own field name only")
    void blankFieldReturns400NamingTheField() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"description\":\"ok\"}")), 400, "Bad Request")
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));
    }

    @Test
    @DisplayName("REQ-026 Q-004: an oversize field is reported under its field name with its limit message")
    void oversizeFieldReturns400NamingTheField() throws Exception {
        expectApiError(mvc.perform(put("/api/notes/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"" + "d".repeat(1001) + "\"}")), 400, "Bad Request")
                .andExpect(jsonPath("$.fieldErrors[0].field").value("description"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("description must be at most 1000 characters"));
    }

    @Test
    @DisplayName("REQ-031: malformed JSON returns 400 with a generic message and no parser detail")
    void malformedJsonReturns400WithGenericMessage() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"a\", broken")), 400, "Bad Request")
                .andExpect(jsonPath("$.message").value("Request body is missing or not valid JSON"))
                .andExpect(content().string(not(containsString("Unexpected"))))
                .andExpect(content().string(not(containsString("line:"))));
    }

    @Test
    @DisplayName("REQ-031: an empty body returns 400")
    void emptyBodyReturns400() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)), 400, "Bad Request")
                .andExpect(jsonPath("$.message").value("Request body is missing or not valid JSON"));
    }

    @Test
    @DisplayName("REQ-031: a wrong JSON type for a field returns 400 unreadable body")
    void wrongJsonTypeReturns400() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":[],\"description\":\"d\"}")), 400, "Bad Request")
                .andExpect(jsonPath("$.message").value("Request body is missing or not valid JSON"));
    }

    @Test
    @DisplayName("REQ-031 D-9: a non-JSON content type returns 415 in the ApiError shape")
    void wrongContentTypeReturns415() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.TEXT_PLAIN).content("hello")),
                415, "Unsupported Media Type")
                .andExpect(jsonPath("$.message").value("Unsupported media type"));
    }

    @Test
    @DisplayName("REQ-031: a non-numeric id returns 400")
    void nonNumericIdReturns400() throws Exception {
        expectApiError(mvc.perform(get("/api/notes/abc")), 400, "Bad Request");
    }

    @Test
    @DisplayName("REQ-017: not found returns 404 with the id in the message")
    void notFoundMessageNamesTheId() throws Exception {
        when(service.get(99)).thenThrow(new NoteNotFoundException(99));

        expectApiError(mvc.perform(get("/api/notes/99")), 404, "Not Found")
                .andExpect(jsonPath("$.message").value("Note 99 not found"));
    }

    @Test
    @DisplayName("REQ-031: an unknown API path returns 404 in the ApiError shape")
    void unknownApiPathReturns404InApiErrorShape() throws Exception {
        expectApiError(mvc.perform(get("/api/unknown")), 404, "Not Found");
    }

    @Test
    @DisplayName("REQ-031: an unknown static path returns 404 in the ApiError shape")
    void unknownStaticPathReturns404InApiErrorShape() throws Exception {
        expectApiError(mvc.perform(get("/unknown.png")), 404, "Not Found");
    }

    @Test
    @DisplayName("REQ-031: wrong methods return 405 in the ApiError shape")
    void wrongMethodsReturn405() throws Exception {
        expectApiError(mvc.perform(post("/api/notes/1")), 405, "Method Not Allowed");
        expectApiError(mvc.perform(patch("/api/notes")), 405, "Method Not Allowed");
        expectApiError(mvc.perform(put("/api/notes")), 405, "Method Not Allowed");
        expectApiError(mvc.perform(delete("/api/notes")), 405, "Method Not Allowed");
    }

    @Test
    @DisplayName("REQ-031: an unacceptable media type returns 406 in the ApiError shape")
    void unacceptableMediaTypeReturns406() throws Exception {
        when(service.list()).thenReturn(List.of(new NoteSummary(1, "t")));

        expectApiError(mvc.perform(get("/api/notes").accept(MediaType.APPLICATION_XML)), 406, "Not Acceptable");
    }

    @Test
    @DisplayName("REQ-005: an idempotency conflict returns 409 with the earlier-attempt hint")
    void idempotencyConflictReturns409() throws Exception {
        when(service.create(eq("key-1"), anyString(), anyString())).thenThrow(new IdempotencyConflictException());

        expectApiError(mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY)), 409, "Conflict")
                .andExpect(jsonPath("$.message").value(containsString("earlier attempt may already have been saved")))
                .andExpect(jsonPath("$.message").value(containsString("check the list")));
    }

    @Test
    @DisplayName("REQ-005: a malformed key returns 400 in the ApiError shape naming the header")
    void malformedIdempotencyKeyReturns400InApiErrorShape() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").header("Idempotency-Key", "bad key!")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY)), 400, "Bad Request")
                .andExpect(jsonPath("$.message").value(containsString("Idempotency-Key")));
    }

    @Test
    @DisplayName("REQ-031: an unexpected exception returns 500 with a generic body only")
    void unexpectedExceptionReturns500WithGenericBodyOnly() throws Exception {
        when(service.get(1)).thenThrow(new RuntimeException("secret internal detail jdbc:h2:file"));

        expectApiError(mvc.perform(get("/api/notes/1")), 500, "Internal Server Error")
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("secret"))))
                .andExpect(content().string(not(containsString("RuntimeException"))))
                .andExpect(content().string(not(containsString("at org."))));
    }

    @Test
    @DisplayName("REQ-031 D-15: a database integrity violation that escapes validation returns 500, not 400")
    void integrityViolationReturns500WithoutSqlDetail() throws Exception {
        when(service.get(1)).thenThrow(new DataIntegrityViolationException(
                "could not execute statement [CHECK constraint violated; SQL INSERT INTO note VALUES ('x')]"));

        expectApiError(mvc.perform(get("/api/notes/1")), 500, "Internal Server Error")
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("INSERT"))))
                .andExpect(content().string(not(containsString("constraint"))))
                .andExpect(content().string(not(containsString("DataIntegrityViolation"))));
    }

    @Test
    @DisplayName("REQ-031: a valid request succeeds after each kind of error")
    void validRequestSucceedsAfterEachKindOfError() throws Exception {
        when(service.create("key-1", "Title", "Text"))
                .thenReturn(new org.example.notes.service.CreateResult(new Note(1, "Title", "Text"), true));
        when(service.get(2)).thenThrow(new RuntimeException("boom"));

        mvc.perform(post("/api/notes/1")).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/unknown")).andExpect(status().isNotFound());
        mvc.perform(get("/api/notes/2")).andExpect(status().isInternalServerError());

        mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated());
    }

    // ---- Logging policy (D-18, C-6): sentinel absence, class-name presence -------------------------------------

    @Test
    @DisplayName("REQ-031 D-18: a database exception is logged by class name, never with its message (note text)")
    void databaseExceptionIsLoggedWithoutItsMessage(CapturedOutput output) throws Exception {
        when(service.get(1)).thenThrow(new DataIntegrityViolationException(
                "could not insert " + SENTINEL, new SQLException("value " + SENTINEL, "23513", 23513)));

        mvc.perform(get("/api/notes/1")).andExpect(status().isInternalServerError());

        assertThat(output.getAll()).contains("DataIntegrityViolationException");
        assertThat(output.getAll()).doesNotContain(SENTINEL);
    }

    @Test
    @DisplayName("REQ-031 D-18: a validation failure with a sentinel title does not log the sentinel")
    void validationFailureDoesNotLogTheSubmittedText(CapturedOutput output) throws Exception {
        mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + SENTINEL + "x".repeat(100) + "\",\"description\":\"d\"}"))
                .andExpect(status().isBadRequest());

        assertThat(output.getAll()).doesNotContain(SENTINEL);
    }

    @Test
    @DisplayName("REQ-031 D-18: malformed JSON containing a sentinel does not log the sentinel")
    void malformedJsonDoesNotLogTheSubmittedText(CapturedOutput output) throws Exception {
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + SENTINEL + "\", broken"))
                .andExpect(status().isBadRequest());

        assertThat(output.getAll()).doesNotContain(SENTINEL);
    }

    @Test
    @DisplayName("REQ-031 D-18: another unexpected exception is logged with its class name")
    void unexpectedExceptionIsLoggedWithItsClassName(CapturedOutput output) throws Exception {
        when(service.get(1)).thenThrow(new IllegalStateException("boom"));

        mvc.perform(get("/api/notes/1")).andExpect(status().isInternalServerError());

        assertThat(output.getAll()).contains("IllegalStateException");
    }

    /** A value Jackson cannot serialise (no properties); its field holds the sentinel. */
    private static final class Unserializable {
        @SuppressWarnings("unused")
        private final String text = SENTINEL;
    }

    @Test
    @DisplayName("REQ-031 D-18: a 5xx mapped by Spring itself is logged by class name, without message or note text")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void frameworkMapped5xxIsLoggedByClassNameOnly(CapturedOutput output) throws Exception {
        when(service.list()).thenReturn((List) List.of(new Unserializable()));

        expectApiError(mvc.perform(get("/api/notes")), 500, "Internal Server Error")
                .andExpect(jsonPath("$.message").value("Internal server error"));

        assertThat(output.getAll()).contains("HttpMessageNotWritableException");
        assertThat(output.getAll()).doesNotContain(SENTINEL);
        assertThat(output.getAll()).doesNotContain("No serializer found");
    }
}
