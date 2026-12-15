package org.example.notes.web;

import org.example.notes.model.Note;
import org.example.notes.service.CreateResult;
import org.example.notes.service.IdempotencyConflictException;
import org.example.notes.service.NoteNotFoundException;
import org.example.notes.service.NoteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** REQ-001..006, REQ-010, BR-004, BR-007, AD-13. Web slice with a mocked service. */
@WebMvcTest(NoteController.class)
@Import(LocalMockMvcConfig.class)
class NoteControllerTest {

    private static final String VALID_BODY = "{\"title\":\"Title\",\"description\":\"Text\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private NoteService service;

    @Test
    void createReturns201WithLocationAndBody() throws Exception {
        when(service.create("Title", "Text")).thenReturn(new Note(5, "Title", "Text"));

        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/notes/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Title"))
                .andExpect(jsonPath("$.description").value("Text"));
    }

    @Test
    void createPassesValuesUntrimmed() throws Exception {
        when(service.create(anyString(), anyString())).thenReturn(new Note(1, " a ", " b "));

        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" a \",\"description\":\" b \"}"))
                .andExpect(status().isCreated());

        verify(service).create(" a ", " b ");
    }

    @Test
    void listReturnsEmptyArrayWhenNoNotes() throws Exception {
        when(service.list()).thenReturn(List.of());

        mvc.perform(get("/api/notes"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", true));
    }

    @Test
    void listReturnsNotes() throws Exception {
        when(service.list()).thenReturn(List.of(new Note(2, "b", "y"), new Note(1, "a", "x")));

        mvc.perform(get("/api/notes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[1].title").value("a"));
    }

    @Test
    void getReturnsNoteWithExactlyThreeFields() throws Exception {
        when(service.get(3)).thenReturn(new Note(3, "t", "d"));

        mvc.perform(get("/api/notes/3"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"id\":3,\"title\":\"t\",\"description\":\"d\"}", true));
    }

    @Test
    void getOfMissingNoteReturns404() throws Exception {
        when(service.get(99)).thenThrow(new NoteNotFoundException(99));

        mvc.perform(get("/api/notes/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Note 99 not found"));
    }

    @Test
    void putReturns200WithUpdatedNote() throws Exception {
        when(service.update(4, "Title", "Text")).thenReturn(new Note(4, "Title", "Text"));

        mvc.perform(put("/api/notes/4").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.title").value("Title"));
    }

    @Test
    void putOfMissingNoteWithValidBodyReturns404() throws Exception {
        when(service.update(eq(99L), anyString(), anyString())).thenThrow(new NoteNotFoundException(99));

        mvc.perform(put("/api/notes/99").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void putOfMissingNoteWithInvalidBodyReturns400BeforeNotFound() throws Exception {
        mvc.perform(put("/api/notes/99").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"description\":\"d\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));

        verifyNoInteractions(service);
    }

    @Test
    void deleteReturns204() throws Exception {
        mvc.perform(delete("/api/notes/6"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).delete(6);
    }

    @Test
    void deleteOfMissingNoteReturns404() throws Exception {
        doThrow(new NoteNotFoundException(8)).when(service).delete(8);

        mvc.perform(delete("/api/notes/8"))
                .andExpect(status().isNotFound());
    }

    @Test
    void idInRequestBodyIsIgnored() throws Exception {
        when(service.update(4, "Title", "Text")).thenReturn(new Note(4, "Title", "Text"));

        mvc.perform(put("/api/notes/4").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":77,\"title\":\"Title\",\"description\":\"Text\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4));

        verify(service).update(4, "Title", "Text");
        verify(service, never()).update(eq(77L), anyString(), anyString());
    }

    @Test
    void unknownJsonPropertiesAreIgnored() throws Exception {
        when(service.create("Title", "Text")).thenReturn(new Note(1, "Title", "Text"));

        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Title\",\"description\":\"Text\",\"colour\":\"red\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        mvc.perform(get("/api/notes/abc"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void idAboveLongMaxReturns400() throws Exception {
        mvc.perform(get("/api/notes/9223372036854775808"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void zeroAndNegativeIdsAreLookedUpAndReturn404() throws Exception {
        when(service.get(anyLong())).thenAnswer(inv -> {
            throw new NoteNotFoundException(inv.getArgument(0));
        });

        mvc.perform(get("/api/notes/0")).andExpect(status().isNotFound());
        mvc.perform(get("/api/notes/-5")).andExpect(status().isNotFound());
    }

    // ---- REQ-005 (AD-02): Idempotency-Key header ---------------------------------------------------------------

    @Test
    void createWithoutHeaderUsesTheKeylessServiceMethodAndReturns201() throws Exception {
        when(service.create("Title", "Text")).thenReturn(new Note(5, "Title", "Text"));

        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated());

        verify(service, never()).create(anyString(), anyString(), anyString());
    }

    @Test
    void createWithValidKeyReturns201WithLocationWhenCreated() throws Exception {
        when(service.create("key_1-A", "Title", "Text"))
                .thenReturn(new CreateResult(new Note(5, "Title", "Text"), true));

        mvc.perform(post("/api/notes").header("Idempotency-Key", "key_1-A")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/notes/5"))
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void replayWithTheSameKeyReturns200WithTheNoteAndNoLocation() throws Exception {
        when(service.create("key-1", "Title", "Text"))
                .thenReturn(new CreateResult(new Note(5, "Title", "Text"), false));

        mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Title"));
    }

    @Test
    void sameKeyWithDifferentContentReturns409InApiErrorShape() throws Exception {
        when(service.create(eq("key-1"), anyString(), anyString())).thenThrow(new IdempotencyConflictException());

        mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("earlier attempt may already have been saved")))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void blankOverLongOrBadlyFormedKeyReturns400AndNeverReachesTheService() throws Exception {
        for (String bad : List.of("", " ", "a".repeat(65), "has space", "semi;colon", "ünï", "a/b", "a.b")) {
            mvc.perform(post("/api/notes").header("Idempotency-Key", bad)
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").isString())
                    .andExpect(jsonPath("$.fieldErrors").isArray());
        }

        verifyNoInteractions(service);
    }

    @Test
    void keyOfExactly64CharactersIsAccepted() throws Exception {
        String key = "k".repeat(64);
        when(service.create(key, "Title", "Text")).thenReturn(new CreateResult(new Note(1, "Title", "Text"), true));

        mvc.perform(post("/api/notes").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidBodyWithAKeyReturns400AndDoesNotReachTheService() throws Exception {
        mvc.perform(post("/api/notes").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\",\"description\":\"d\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));

        verifyNoInteractions(service);
    }

    @Test
    void validationFailuresNeverReachTheService() throws Exception {
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + "a".repeat(101) + "\",\"description\":\"d\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"   \"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
        verify(service, never()).create(any(), any());
    }
}
