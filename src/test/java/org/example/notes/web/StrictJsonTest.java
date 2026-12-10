package org.example.notes.web;

import org.example.notes.persistence.NoteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * REQ-006, BR-004, F-13(a): JSON numbers, booleans, arrays and objects are rejected as text. This test also pins the
 * behaviour so that a later Jackson upgrade that changes the coercion defaults is noticed.
 */
@SpringBootTest
@AutoConfigureMockMvc
class StrictJsonTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private NoteRepository repository;

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"title\":123,\"description\":\"d\"}",
            "{\"title\":true,\"description\":\"d\"}",
            "{\"title\":1.5,\"description\":\"d\"}",
            "{\"title\":[\"a\"],\"description\":\"d\"}",
            "{\"title\":{\"a\":1},\"description\":\"d\"}",
            "{\"title\":\"t\",\"description\":123}",
            "{\"title\":\"t\",\"description\":false}",
            "{\"title\":\"t\",\"description\":[\"a\"]}",
            "{\"title\":\"t\",\"description\":{\"a\":1}}"
    })
    void nonStringScalarsAreRejectedAndNothingIsStored(String body) throws Exception {
        int before = repository.findAll().size();

        mvc.perform(post("/api/notes").header("Host", "127.0.0.1:80")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isString());

        assertThat(repository.findAll()).hasSize(before);
    }

    @Test
    void stringValuesAreStillAccepted() throws Exception {
        mvc.perform(post("/api/notes").header("Host", "127.0.0.1:80")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"123\",\"description\":\"true\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("123"))
                .andExpect(jsonPath("$.description").value("true"));
    }
}
