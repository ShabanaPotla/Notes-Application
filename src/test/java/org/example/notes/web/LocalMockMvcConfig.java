package org.example.notes.web;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Makes every MockMvc request look like a request to {@code 127.0.0.1:8080}, so tests that are not about
 * {@link LocalRequestFilter} pass its Host check (CON-001). MockMvc sends no Host header on its own.
 */
@TestConfiguration(proxyBeanMethods = false)
public class LocalMockMvcConfig {

    public static final String HOST = "127.0.0.1:8080";
    public static final int PORT = 8080;

    @Bean
    MockMvcBuilderCustomizer localRequestDefaults() {
        return builder -> builder.defaultRequest(get("/").header("Host", HOST).with(request -> {
            request.setLocalPort(PORT);
            return request;
        }));
    }
}
