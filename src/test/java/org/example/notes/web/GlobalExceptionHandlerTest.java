package org.example.notes.web;

import org.example.notes.model.Note;
import org.example.notes.service.NoteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** REQ-006, REQ-010, BR-004, BR-007, AD-05, AD-14, AD-20: every error has the single ApiError JSON shape. */
@WebMvcTest(NoteController.class)
@Import(LocalMockMvcConfig.class)
class GlobalExceptionHandlerTest {

    private static final String VALID_BODY = "{\"title\":\"Title\",\"description\":\"Text\"}";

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

    @Test
    void postToItemPathReturns405() throws Exception {
        expectApiError(mvc.perform(post("/api/notes/1")), 405, "Method Not Allowed");
    }

    @Test
    void patchOnCollectionReturns405() throws Exception {
        expectApiError(mvc.perform(patch("/api/notes")), 405, "Method Not Allowed");
    }

    @Test
    void putOnCollectionReturns405() throws Exception {
        expectApiError(mvc.perform(put("/api/notes")), 405, "Method Not Allowed");
    }

    @Test
    void deleteOnCollectionReturns405() throws Exception {
        expectApiError(mvc.perform(delete("/api/notes")), 405, "Method Not Allowed");
    }

    @Test
    void unknownApiPathReturns404InApiErrorShape() throws Exception {
        expectApiError(mvc.perform(get("/api/unknown")), 404, "Not Found");
    }

    @Test
    void unknownStaticPathReturns404InApiErrorShape() throws Exception {
        expectApiError(mvc.perform(get("/unknown.png")), 404, "Not Found");
    }

    @Test
    void unacceptableMediaTypeReturns406InApiErrorShape() throws Exception {
        when(service.list()).thenReturn(List.of(new Note(1, "t", "d")));

        expectApiError(mvc.perform(get("/api/notes").accept(MediaType.APPLICATION_XML)), 406, "Not Acceptable");
    }

    @Test
    void malformedJsonReturns400WithGenericMessage() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"a\", broken")), 400, "Bad Request")
                .andExpect(jsonPath("$.message").value("Request body is missing or not valid JSON"))
                .andExpect(content().string(not(containsString("Unexpected"))))
                .andExpect(content().string(not(containsString("line:"))));
    }

    @Test
    void emptyBodyReturns400() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)), 400, "Bad Request")
                .andExpect(jsonPath("$.message").value("Request body is missing or not valid JSON"));
    }

    @Test
    void wrongContentTypeReturns400WithoutAcceptHeader() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.TEXT_PLAIN).content("hello")),
                400, "Bad Request")
                .andExpect(header().doesNotExist("Accept"));
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        expectApiError(mvc.perform(get("/api/notes/abc")), 400, "Bad Request");
    }

    @Test
    void missingFieldsReturn400NamingBothFields() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content("{}")),
                400, "Bad Request")
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2))
                .andExpect(jsonPath("$.fieldErrors[?(@.field=='title')].message").value("title must not be blank"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field=='description')].message")
                        .value("description must not be blank"));
    }

    @Test
    void blankFieldReturns400NamingTheField() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"description\":\"ok\"}")), 400, "Bad Request")
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));
    }

    @Test
    void oversizeFieldReturns400NamingTheField() throws Exception {
        expectApiError(mvc.perform(put("/api/notes/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"" + "d".repeat(1001) + "\"}")), 400, "Bad Request")
                .andExpect(jsonPath("$.fieldErrors[0].field").value("description"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("description must be at most 1000 characters"));
    }

    @Test
    void notFoundMessageNamesTheId() throws Exception {
        when(service.get(99)).thenThrow(new org.example.notes.service.NoteNotFoundException(99));

        expectApiError(mvc.perform(get("/api/notes/99")), 404, "Not Found")
                .andExpect(jsonPath("$.message").value("Note 99 not found"));
    }

    @Test
    void idempotencyConflictReturns409InApiErrorShapeWithTheEarlierAttemptHint() throws Exception {
        when(service.create(org.mockito.ArgumentMatchers.eq("key-1"), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new org.example.notes.service.IdempotencyConflictException());

        expectApiError(mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY)), 409, "Conflict")
                .andExpect(jsonPath("$.message").value(containsString("earlier attempt may already have been saved")))
                .andExpect(jsonPath("$.message").value(containsString("check the list")));
    }

    @Test
    void malformedIdempotencyKeyReturns400InApiErrorShape() throws Exception {
        expectApiError(mvc.perform(post("/api/notes").header("Idempotency-Key", "bad key!")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY)), 400, "Bad Request")
                .andExpect(jsonPath("$.message").value(containsString("Idempotency-Key")));
    }

    @Test
    void unexpectedExceptionReturns500WithGenericBodyOnly() throws Exception {
        when(service.get(1)).thenThrow(new RuntimeException("secret internal detail jdbc:h2:file"));

        expectApiError(mvc.perform(get("/api/notes/1")), 500, "Internal Server Error")
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("secret"))))
                .andExpect(content().string(not(containsString("RuntimeException"))))
                .andExpect(content().string(not(containsString("at org."))));
    }

    @Test
    void validRequestSucceedsAfterEachKindOfError() throws Exception {
        when(service.create("Title", "Text")).thenReturn(new Note(1, "Title", "Text"));
        when(service.get(2)).thenThrow(new RuntimeException("boom"));

        mvc.perform(post("/api/notes/1")).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/unknown")).andExpect(status().isNotFound());
        mvc.perform(get("/api/notes/2")).andExpect(status().isInternalServerError());

        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated());
    }
}
