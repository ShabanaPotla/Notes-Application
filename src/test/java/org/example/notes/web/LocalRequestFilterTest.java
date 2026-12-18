package org.example.notes.web;

import org.example.notes.model.Note;
import org.example.notes.service.CreateResult;
import org.example.notes.service.NoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
 * Security hardening (D-7, no REQ): CON-001 Host and Origin rules and the browser protection headers, plus CON-004
 * (H2 console not exposed). Every case sets Host and the local port explicitly because MockMvc sends neither on its
 * own (and the JDK HttpClient cannot send a hostile Host). Display names carry CON-001 or SEC.
 */
@WebMvcTest(NoteController.class)
@TestPropertySource(properties = "notes.allowed-hosts=127.0.0.1,localhost,notes.example")
class LocalRequestFilterTest {

    private static final String REJECTION = "Request rejected: unexpected Host or Origin header";
    private static final String CSP = "default-src 'self'; frame-ancestors 'none'";
    private static final String BODY = "{\"title\":\"Title\",\"description\":\"Text\"}";
    private static final String KEY = "Idempotency-Key";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private NoteService service;

    @BeforeEach
    void stubService() {
        when(service.list()).thenReturn(List.of());
        when(service.create(anyString(), anyString(), anyString()))
                .thenReturn(new CreateResult(new Note(1, "Title", "Text"), true));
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

    private static MockHttpServletRequestBuilder createRequest() {
        return post("/api/notes").header(KEY, "key-1").contentType(MediaType.APPLICATION_JSON).content(BODY);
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

    @ParameterizedTest(name = "CON-001 SEC: allowed host {0} passes")
    @ValueSource(strings = {"127.0.0.1:8080", "localhost:8080", "LOCALHOST:8080", "LocalHost:8080",
            "notes.example:8080"})
    void allowedHostsPass(String host) throws Exception {
        send(get("/api/notes"), host, 8080).andExpect(status().isOk());
    }

    @ParameterizedTest(name = "CON-001 SEC: hostile host on {0} is rejected")
    @ValueSource(strings = {"/", "/api/notes"})
    void hostileHostIsRejectedOnEveryPath(String path) throws Exception {
        expectRejected(send(get(path), "evil.example:8080", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: a missing Host is rejected")
    void missingHostIsRejected() throws Exception {
        expectRejected(send(get("/api/notes"), null, 8080));
        expectRejected(send(get("/"), null, 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: a Host without a port is rejected when the local port is not 80")
    void hostWithoutPortIsRejectedWhenLocalPortIsNot80() throws Exception {
        expectRejected(send(get("/api/notes"), "127.0.0.1", 8080));
        expectRejected(send(get("/"), "localhost", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: a Host without a port passes when the local port is 80")
    void hostWithoutPortPassesWhenLocalPortIs80() throws Exception {
        send(get("/api/notes"), "127.0.0.1", 80).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CON-001 SEC: a port mismatch is rejected")
    void portMismatchIsRejected() throws Exception {
        expectRejected(send(get("/api/notes"), "127.0.0.1:9999", 8080));
        expectRejected(send(get("/"), "localhost:9999", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: the port is taken from the real local port")
    void portIsTakenFromTheRealLocalPort() throws Exception {
        send(get("/api/notes"), "127.0.0.1:43210", 43210).andExpect(status().isOk());
        expectRejected(send(get("/api/notes"), "127.0.0.1:8080", 43210));
    }

    @Test
    @DisplayName("CON-001 SEC: IPv6 hosts are rejected by the default list and not split on colons")
    void ipv6HostIsRejectedByDefaultListAndNotSplitOnColons() throws Exception {
        expectRejected(send(get("/api/notes"), "[::1]:8080", 8080));
        expectRejected(send(get("/"), "[::1]:8080", 8080));
        expectRejected(send(get("/api/notes"), "::1", 8080));
        expectRejected(send(get("/api/notes"), "[::1", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: trailing-dot and suffix hosts are rejected")
    void trailingDotAndSuffixHostsAreRejected() throws Exception {
        expectRejected(send(get("/api/notes"), "localhost.:8080", 8080));
        expectRejected(send(get("/api/notes"), "127.0.0.1.:8080", 8080));
        expectRejected(send(get("/api/notes"), "evil.localhost:8080", 8080));
        expectRejected(send(get("/api/notes"), "localhost.evil.example:8080", 8080));
        expectRejected(send(get("/api/notes"), "xlocalhost:8080", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: malformed ports are rejected")
    void malformedPortsAreRejected() throws Exception {
        expectRejected(send(get("/api/notes"), "127.0.0.1:", 8080));
        expectRejected(send(get("/api/notes"), "127.0.0.1:80a", 8080));
        expectRejected(send(get("/api/notes"), "127.0.0.1:8080:8080", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: the rejection body never echoes the hostile value")
    void rejectedBodyNeverEchoesTheHostileValue() throws Exception {
        expectRejected(send(get("/api/notes"), "evil-marker.example:8080", 8080))
                .andExpect(content().string(not(containsString("evil-marker"))));
    }

    @Test
    @DisplayName("CON-001 SEC: Origin null on POST is rejected")
    void nullOriginOnPostIsRejected() throws Exception {
        expectRejected(send(createRequest().header("Origin", "null"), "127.0.0.1:8080", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: a foreign Origin on POST is rejected")
    void foreignOriginOnPostIsRejected() throws Exception {
        expectRejected(send(createRequest().header("Origin", "http://evil.example"), "127.0.0.1:8080", 8080));
        expectRejected(send(createRequest().header("Origin", "http://evil.example:8080"), "127.0.0.1:8080", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: an Origin with the wrong port or scheme is rejected")
    void originWithWrongPortOrSchemeIsRejected() throws Exception {
        expectRejected(send(createRequest().header("Origin", "http://127.0.0.1:9999"), "127.0.0.1:8080", 8080));
        expectRejected(send(createRequest().header("Origin", "https://127.0.0.1:8080"), "127.0.0.1:8080", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: a foreign Origin is rejected on PUT and DELETE too")
    void foreignOriginIsRejectedOnPutAndDeleteToo() throws Exception {
        expectRejected(send(put("/api/notes/1").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Origin", "http://evil.example"), "127.0.0.1:8080", 8080));
        expectRejected(send(delete("/api/notes/1").header("Origin", "http://evil.example"),
                "127.0.0.1:8080", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: multiple Origin values are rejected")
    void multipleOriginValuesAreRejected() throws Exception {
        expectRejected(send(createRequest()
                .header("Origin", "http://127.0.0.1:8080", "http://127.0.0.1:8080"), "127.0.0.1:8080", 8080));
    }

    @Test
    @DisplayName("CON-001 SEC: a matching Origin on POST is accepted")
    void matchingOriginOnPostIsAccepted() throws Exception {
        send(createRequest().header("Origin", "http://127.0.0.1:8080"), "127.0.0.1:8080", 8080)
                .andExpect(status().isCreated());
        send(createRequest().header("Origin", "http://LOCALHOST:8080"), "localhost:8080", 8080)
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("CON-001 SEC: an absent Origin on POST is accepted")
    void absentOriginOnPostIsAccepted() throws Exception {
        send(createRequest(), "127.0.0.1:8080", 8080).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("CON-001 SEC: Origin is not checked on GET")
    void originIsNotCheckedOnGet() throws Exception {
        send(get("/api/notes").header("Origin", "http://evil.example"), "127.0.0.1:8080", 8080)
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("CON-001 SEC: security headers are present on success, error and not-found responses")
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
    @DisplayName("CON-001 SEC: security headers are present on the static page")
    void securityHeadersArePresentOnTheStaticPage() throws Exception {
        send(get("/"), "127.0.0.1:8080", 8080)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CSP))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    @DisplayName("CON-001 SEC: Cache-Control no-store is set on /api paths only")
    void noStoreIsSetOnApiPathsOnly() throws Exception {
        send(get("/api/notes"), "127.0.0.1:8080", 8080)
                .andExpect(header().string("Cache-Control", "no-store"));
        send(get("/"), "127.0.0.1:8080", 8080)
                .andExpect(header().string("Cache-Control", not(containsString("no-store"))));
    }

    @Test
    @DisplayName("CON-004: the H2 console is not exposed")
    void h2ConsoleIsNotExposed() throws Exception {
        send(get("/h2-console"), "127.0.0.1:8080", 8080).andExpect(status().isNotFound());
    }
}
