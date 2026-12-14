package org.example.notes.web;

import org.example.notes.model.Note;
import org.example.notes.service.NoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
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
 * CON-001, AD-16, 18.4: Host and Origin rules and the browser protection headers. Every case sets Host and the local
 * port explicitly because MockMvc sends neither on its own (and the JDK HttpClient cannot send a hostile Host).
 */
@WebMvcTest(NoteController.class)
@TestPropertySource(properties = "notes.allowed-hosts=127.0.0.1,localhost,notes.example")
class LocalRequestFilterTest {

    private static final String REJECTION = "Request rejected: unexpected Host or Origin header";
    private static final String CSP = "default-src 'self'; frame-ancestors 'none'";
    private static final String BODY = "{\"title\":\"Title\",\"description\":\"Text\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private NoteService service;

    @BeforeEach
    void stubService() {
        when(service.list(null, null, null)).thenReturn(new org.example.notes.service.NotePage(List.of(), 0));
        when(service.create(anyString(), anyString())).thenReturn(org.example.notes.TestNotes.note(1, "Title", "Text"));
    }

    private static MockHttpServletRequestBuilder withLocal(MockHttpServletRequestBuilder builder, String host,
                                                          int localPort) {
        MockHttpServletRequestBuilder result = host == null ? builder : builder.header("Host", host);
        return result.with((MockHttpServletRequest request) -> {
            request.setLocalPort(localPort);
            return request;
        });
    }

    private ResultActions send(MockHttpServletRequestBuilder builder, String host, int localPort) throws Exception {
        return mvc.perform(withLocal(builder, host, localPort));
    }

    private static ResultActions expectRejected(ResultActions result) throws Exception {
        return result.andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(REJECTION))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(header().string("Content-Security-Policy", CSP))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"127.0.0.1:8080", "localhost:8080", "LOCALHOST:8080", "LocalHost:8080",
            "notes.example:8080"})
    void allowedHostsPass(String host) throws Exception {
        send(get("/api/notes"), host, 8080).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/api/notes"})
    void hostileHostIsRejectedOnEveryPath(String path) throws Exception {
        expectRejected(send(get(path), "evil.example:8080", 8080));
    }

    @Test
    void missingHostIsRejected() throws Exception {
        expectRejected(send(get("/api/notes"), null, 8080));
        expectRejected(send(get("/"), null, 8080));
    }

    @Test
    void hostWithoutPortIsRejectedWhenLocalPortIsNot80() throws Exception {
        expectRejected(send(get("/api/notes"), "127.0.0.1", 8080));
        expectRejected(send(get("/"), "localhost", 8080));
    }

    @Test
    void hostWithoutPortPassesWhenLocalPortIs80() throws Exception {
        send(get("/api/notes"), "127.0.0.1", 80).andExpect(status().isOk());
    }

    @Test
    void portMismatchIsRejected() throws Exception {
        expectRejected(send(get("/api/notes"), "127.0.0.1:9999", 8080));
        expectRejected(send(get("/"), "localhost:9999", 8080));
    }

    @Test
    void portIsTakenFromTheRealLocalPort() throws Exception {
        send(get("/api/notes"), "127.0.0.1:43210", 43210).andExpect(status().isOk());
        expectRejected(send(get("/api/notes"), "127.0.0.1:8080", 43210));
    }

    @Test
    void ipv6HostIsRejectedByDefaultListAndNotSplitOnColons() throws Exception {
        expectRejected(send(get("/api/notes"), "[::1]:8080", 8080));
        expectRejected(send(get("/"), "[::1]:8080", 8080));
        expectRejected(send(get("/api/notes"), "::1", 8080));
        expectRejected(send(get("/api/notes"), "[::1", 8080));
    }

    @Test
    void trailingDotAndSuffixHostsAreRejected() throws Exception {
        expectRejected(send(get("/api/notes"), "localhost.:8080", 8080));
        expectRejected(send(get("/api/notes"), "127.0.0.1.:8080", 8080));
        expectRejected(send(get("/api/notes"), "evil.localhost:8080", 8080));
        expectRejected(send(get("/api/notes"), "localhost.evil.example:8080", 8080));
        expectRejected(send(get("/api/notes"), "xlocalhost:8080", 8080));
    }

    @Test
    void malformedPortsAreRejected() throws Exception {
        expectRejected(send(get("/api/notes"), "127.0.0.1:", 8080));
        expectRejected(send(get("/api/notes"), "127.0.0.1:80a", 8080));
        expectRejected(send(get("/api/notes"), "127.0.0.1:8080:8080", 8080));
    }

    @Test
    void rejectedBodyNeverEchoesTheHostileValue() throws Exception {
        expectRejected(send(get("/api/notes"), "evil-marker.example:8080", 8080))
                .andExpect(content().string(not(containsString("evil-marker"))));
    }

    @Test
    void nullOriginOnPostIsRejected() throws Exception {
        expectRejected(send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "null"), "127.0.0.1:8080", 8080));
    }

    @Test
    void foreignOriginOnPostIsRejected() throws Exception {
        expectRejected(send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "http://evil.example"), "127.0.0.1:8080", 8080));
        expectRejected(send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "http://evil.example:8080"), "127.0.0.1:8080", 8080));
    }

    @Test
    void originWithWrongPortOrSchemeIsRejected() throws Exception {
        expectRejected(send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "http://127.0.0.1:9999"), "127.0.0.1:8080", 8080));
        expectRejected(send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "https://127.0.0.1:8080"), "127.0.0.1:8080", 8080));
    }

    @Test
    void foreignOriginIsRejectedOnPutAndDeleteToo() throws Exception {
        expectRejected(send(put("/api/notes/1").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "http://evil.example"), "127.0.0.1:8080", 8080));
        expectRejected(send(delete("/api/notes/1").header("Origin", "http://evil.example"),
                "127.0.0.1:8080", 8080));
    }

    @Test
    void multipleOriginValuesAreRejected() throws Exception {
        expectRejected(send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "http://127.0.0.1:8080", "http://127.0.0.1:8080"), "127.0.0.1:8080", 8080));
    }

    @Test
    void matchingOriginOnPostIsAccepted() throws Exception {
        send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "http://127.0.0.1:8080"), "127.0.0.1:8080", 8080)
                .andExpect(status().isCreated());
        send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "http://LOCALHOST:8080"), "localhost:8080", 8080)
                .andExpect(status().isCreated());
    }

    @Test
    void absentOriginOnPostIsAccepted() throws Exception {
        send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY), "127.0.0.1:8080", 8080)
                .andExpect(status().isCreated());
    }

    @Test
    void originIsNotCheckedOnGet() throws Exception {
        send(get("/api/notes").header("Origin", "http://evil.example"), "127.0.0.1:8080", 8080)
                .andExpect(status().isOk());
    }

    @Test
    void securityHeadersArePresentOnSuccessErrorAndNotFoundResponses() throws Exception {
        send(get("/api/notes"), "127.0.0.1:8080", 8080)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CSP))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        send(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content("{bad"), "127.0.0.1:8080", 8080)
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Security-Policy", CSP))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        send(get("/api/unknown"), "127.0.0.1:8080", 8080)
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Security-Policy", CSP))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        send(get("/missing.png"), "127.0.0.1:8080", 8080)
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Security-Policy", CSP))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void securityHeadersArePresentOnTheStaticPage() throws Exception {
        send(get("/"), "127.0.0.1:8080", 8080)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CSP))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void noStoreIsSetOnApiPathsOnly() throws Exception {
        send(get("/api/notes"), "127.0.0.1:8080", 8080)
                .andExpect(header().string("Cache-Control", "no-store"));
        send(get("/"), "127.0.0.1:8080", 8080)
                .andExpect(header().string("Cache-Control", not(containsString("no-store"))));
    }

    @Test
    void h2ConsoleIsNotExposed() throws Exception {
        send(get("/h2-console"), "127.0.0.1:8080", 8080).andExpect(status().isNotFound());
    }
}
