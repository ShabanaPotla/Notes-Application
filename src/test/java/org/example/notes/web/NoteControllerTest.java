package org.example.notes.web;

import jakarta.validation.Constraint;
import org.example.notes.model.Note;
import org.example.notes.model.NoteSummary;
import org.example.notes.service.CreateResult;
import org.example.notes.service.IdempotencyConflictException;
import org.example.notes.service.NoteNotFoundException;
import org.example.notes.service.NoteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.annotation.Validated;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web slice with a mocked service. Covers REQ-001..REQ-008, REQ-013, REQ-014, REQ-017, REQ-020, REQ-023..REQ-027
 * (API side), D-4 and the create check order of architecture section 7 (C-7, one test per row).
 */
@WebMvcTest(NoteController.class)
@Import(LocalMockMvcConfig.class)
class NoteControllerTest {

    private static final String VALID_BODY = "{\"title\":\"Title\",\"description\":\"Text\"}";
    private static final String INVALID_BODY = "{\"title\":\"\",\"description\":\"Text\"}";
    private static final String KEY_HEADER = "Idempotency-Key";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private NoteService service;

    // ---- Create: success paths -------------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-001 REQ-002 REQ-005: create with a valid key returns 201, Location and the note")
    void createReturns201WithLocationAndBody() throws Exception {
        when(service.create("key_1-A", "Title", "Text"))
                .thenReturn(new CreateResult(new Note(5, "Title", "Text"), true));

        mvc.perform(post("/api/notes").header(KEY_HEADER, "key_1-A")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/notes/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Title"))
                .andExpect(jsonPath("$.description").value("Text"));
    }

    @Test
    @DisplayName("REQ-005: a replay with the same key returns 200, the stored note and no Location")
    void replayWithTheSameKeyReturns200WithTheNoteAndNoLocation() throws Exception {
        when(service.create("key-1", "Title", "Text"))
                .thenReturn(new CreateResult(new Note(5, "Title", "Text"), false));

        mvc.perform(post("/api/notes").header(KEY_HEADER, "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Title"));
    }

    @Test
    @DisplayName("REQ-005 REQ-028: the same key with different content returns 409 in the ApiError shape")
    void sameKeyWithDifferentContentReturns409InApiErrorShape() throws Exception {
        when(service.create(eq("key-1"), anyString(), anyString())).thenThrow(new IdempotencyConflictException());

        mvc.perform(post("/api/notes").header(KEY_HEADER, "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(
                        containsString("earlier attempt may already have been saved")))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    @DisplayName("Q-011: create passes the values to the service untrimmed")
    void createPassesValuesUntrimmed() throws Exception {
        when(service.create(eq("key-1"), anyString(), anyString()))
                .thenReturn(new CreateResult(new Note(1, " a ", " b "), true));

        mvc.perform(post("/api/notes").header(KEY_HEADER, "key-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" a \",\"description\":\" b \"}"))
                .andExpect(status().isCreated());

        verify(service).create("key-1", " a ", " b ");
    }

    @Test
    @DisplayName("REQ-005: a key of exactly 64 characters is accepted, 65 is rejected")
    void keyLengthLimitIs64() throws Exception {
        String key = "k".repeat(64);
        when(service.create(key, "Title", "Text")).thenReturn(new CreateResult(new Note(1, "Title", "Text"), true));

        mvc.perform(post("/api/notes").header(KEY_HEADER, key)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/notes").header(KEY_HEADER, "k".repeat(65))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("REQ-013: unknown JSON properties are ignored")
    void unknownJsonPropertiesAreIgnored() throws Exception {
        when(service.create("key-1", "Title", "Text"))
                .thenReturn(new CreateResult(new Note(1, "Title", "Text"), true));

        mvc.perform(post("/api/notes").header(KEY_HEADER, "key-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Title\",\"description\":\"Text\",\"colour\":\"red\"}"))
                .andExpect(status().isCreated());
    }

    // ---- Create check order (architecture section 7, C-7): one test per row (a)..(f) ------------------------

    @Test
    @DisplayName("REQ-027 check order (a): missing key and invalid body give 400 with fieldErrors naming the field")
    void checkOrderA_missingKeyAndInvalidBody() throws Exception {
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
                .andExpect(jsonPath("$.fieldErrors[0].message").isString());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-027 check order (b): malformed key and invalid body give 400 with fieldErrors")
    void checkOrderB_malformedKeyAndInvalidBody() throws Exception {
        mvc.perform(post("/api/notes").header(KEY_HEADER, "bad key!")
                        .contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-005 check order (c): missing key and valid body give 400, key message, empty fieldErrors")
    void checkOrderC_missingKeyAndValidBody() throws Exception {
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("Idempotency-Key")))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.fieldErrors").isEmpty());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-005 check order (d): empty or pattern-violating key and valid body give the same as (c)")
    void checkOrderD_emptyOrBadKeyAndValidBody() throws Exception {
        for (String bad : List.of("", " ", "a".repeat(65), "has space", "semi;colon", "\u00FCn\u00EF", "a/b", "a.b",
                "key-1,key-2")) {
            mvc.perform(post("/api/notes").header(KEY_HEADER, bad)
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(containsString("Idempotency-Key")))
                    .andExpect(jsonPath("$.fieldErrors").isEmpty());
        }

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-031 check order (e): missing key and malformed JSON give 400 unreadable body")
    void checkOrderE_missingKeyAndMalformedJson() throws Exception {
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content("{\"title\": \"a\", broken"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is missing or not valid JSON"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-031 check order (f): missing key and text/plain give 415")
    void checkOrderF_missingKeyAndTextPlain() throws Exception {
        mvc.perform(post("/api/notes").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-024 REQ-025 REQ-027: validation failures never reach the service")
    void validationFailuresNeverReachTheService() throws Exception {
        mvc.perform(post("/api/notes").header(KEY_HEADER, "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
        mvc.perform(post("/api/notes").header(KEY_HEADER, "key-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + "a".repeat(101) + "\",\"description\":\"d\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/notes").header(KEY_HEADER, "key-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/notes").header(KEY_HEADER, "key-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\\u200B\",\"description\":\"d\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("C-7: NoteController has no class-level validation annotation and no constraint on any parameter")
    void controllerKeepsFrameworkOptionalHeaderBindingAndNoMethodValidation() {
        assertThat(NoteController.class.isAnnotationPresent(Validated.class)).isFalse();
        for (Method method : NoteController.class.getDeclaredMethods()) {
            for (var parameterAnnotations : method.getParameterAnnotations()) {
                for (Annotation annotation : parameterAnnotations) {
                    assertThat(annotation.annotationType().isAnnotationPresent(Constraint.class))
                            .as("constraint annotation %s on %s", annotation, method.getName())
                            .isFalse();
                }
            }
        }
    }

    // ---- List, get ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-009: the list is an empty array when there are no notes")
    void listReturnsEmptyArrayWhenNoNotes() throws Exception {
        when(service.list()).thenReturn(List.of());

        mvc.perform(get("/api/notes"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", true));
    }

    @Test
    @DisplayName("REQ-006 REQ-007: the list has exactly id and title per entry")
    void listReturnsIdAndTitleOnly() throws Exception {
        when(service.list()).thenReturn(List.of(new NoteSummary(2, "b"), new NoteSummary(1, "a")));

        mvc.perform(get("/api/notes"))
                .andExpect(status().isOk())
                .andExpect(content().json("[{\"id\":2,\"title\":\"b\"},{\"id\":1,\"title\":\"a\"}]", true));
    }

    @Test
    @DisplayName("REQ-008 REQ-012: get returns the note with exactly id, title and description")
    void getReturnsNoteWithExactlyThreeFields() throws Exception {
        when(service.get(3)).thenReturn(new Note(3, "t", "d"));

        mvc.perform(get("/api/notes/3"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"id\":3,\"title\":\"t\",\"description\":\"d\"}", true));
    }

    @Test
    @DisplayName("REQ-017: get of a missing note returns 404 with the id in the message")
    void getOfMissingNoteReturns404() throws Exception {
        when(service.get(99)).thenThrow(new NoteNotFoundException(99));

        mvc.perform(get("/api/notes/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Note 99 not found"));
    }

    // ---- Update --------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-013 REQ-014: put returns 200 with the updated note")
    void putReturns200WithUpdatedNote() throws Exception {
        when(service.update(4, "Title", "Text")).thenReturn(new Note(4, "Title", "Text"));

        mvc.perform(put("/api/notes/4").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.title").value("Title"));
    }

    @Test
    @DisplayName("REQ-017: put of a missing note with a valid body returns 404")
    void putOfMissingNoteWithValidBodyReturns404() throws Exception {
        when(service.update(eq(99L), anyString(), anyString())).thenThrow(new NoteNotFoundException(99));

        mvc.perform(put("/api/notes/99").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("REQ-027 BR-004: put with an invalid body and a missing id returns 400 before the existence check")
    void putOfMissingNoteWithInvalidBodyReturns400BeforeNotFound() throws Exception {
        mvc.perform(put("/api/notes/99").contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-014: an id in the request body is ignored")
    void idInRequestBodyIsIgnored() throws Exception {
        when(service.update(4, "Title", "Text")).thenReturn(new Note(4, "Title", "Text"));

        mvc.perform(put("/api/notes/4").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":77,\"title\":\"Title\",\"description\":\"Text\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4));

        verify(service).update(4, "Title", "Text");
        verify(service, never()).update(eq(77L), anyString(), anyString());
    }

    // ---- Delete ----------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-020: delete returns 204 with no body")
    void deleteReturns204() throws Exception {
        mvc.perform(delete("/api/notes/6"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).delete(6);
    }

    @Test
    @DisplayName("REQ-023: delete of a missing note returns 404")
    void deleteOfMissingNoteReturns404() throws Exception {
        doThrow(new NoteNotFoundException(8)).when(service).delete(8);

        mvc.perform(delete("/api/notes/8"))
                .andExpect(status().isNotFound());
    }

    // ---- Path ids --------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("REQ-031: a non-numeric id returns 400 and never reaches the service")
    void nonNumericIdReturns400() throws Exception {
        mvc.perform(get("/api/notes/abc")).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-031: an id above Long.MAX_VALUE returns 400 and never reaches the service")
    void idAboveLongMaxReturns400() throws Exception {
        mvc.perform(get("/api/notes/9223372036854775808")).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("REQ-017: ids 0 and negative are looked up and return 404")
    void zeroAndNegativeIdsAreLookedUpAndReturn404() throws Exception {
        when(service.get(anyLong())).thenAnswer(inv -> {
            throw new NoteNotFoundException(inv.getArgument(0));
        });

        mvc.perform(get("/api/notes/0")).andExpect(status().isNotFound());
        mvc.perform(get("/api/notes/-5")).andExpect(status().isNotFound());
    }
}
