package org.example.notes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CON-001, CON-004: the application context starts with the intended local-only configuration (full context). */
@SpringBootTest
@AutoConfigureMockMvc
class ContextLoadsTest {

    @Autowired
    private Environment environment;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CON-001: the context starts and binds to the loopback address only")
    void contextStartsAndBindsToLoopbackOnly() {
        assertThat(environment.getProperty("server.address")).isEqualTo("127.0.0.1");
    }

    @Test
    @DisplayName("CON-004: the H2 console is not available")
    void h2ConsoleIsNotAvailable() throws Exception {
        mockMvc.perform(get("/h2-console").header("Host", "127.0.0.1:80"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CON-004: multipart uploads are disabled")
    void multipartUploadsAreDisabled() {
        assertThat(environment.getProperty("spring.servlet.multipart.enabled")).isEqualTo("false");
    }
}
