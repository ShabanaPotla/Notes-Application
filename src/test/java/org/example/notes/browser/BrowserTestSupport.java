package org.example.notes.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.opentest4j.TestAbortedException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Base for the Playwright tests (REQ-034, REQ-031): the real application on a random port with the in-memory test
 * database (never ./data, D-19), one Playwright and one Browser per browser and class, and state reset through the HTTP
 * API. Tests build a fresh {@link BrowserSession} each.
 */
@Tag("browser")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class BrowserTestSupport {

    private static Playwright playwright;
    private static final Map<String, Browser> BROWSERS = new HashMap<>();

    @LocalServerPort
    private int port;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeAll
    static void startPlaywright() {
        // A failure here (for example the browser download) fails every browser test loudly.
        playwright = Playwright.create();
        // Web-first assertions retry until this explicit timeout; there are no fixed waits (architecture 11.1).
        PlaywrightAssertions.setDefaultAssertionTimeout(10_000);
    }

    @AfterAll
    static void stopPlaywright() {
        BROWSERS.values().forEach(Browser::close);
        BROWSERS.clear();
        if (playwright != null) {
            playwright.close();
            playwright = null;
        }
    }

    protected final String baseUrl() {
        return "http://127.0.0.1:" + port + "/";
    }

    protected final BrowserSession session(BrowserSpec spec) {
        Browser browser = BROWSERS.get(spec.name());
        if (browser == null) {
            try {
                browser = BrowserMatrix.launchOrSkip(spec, () -> spec.launch(playwright));
            } catch (TestAbortedException skipped) {
                BrowserReport.skipped(spec, skipped.getMessage());
                throw skipped;
            }
            BROWSERS.put(spec.name(), browser);
            BrowserReport.ran(spec, browser.version());
        }
        return new BrowserSession(browser);
    }

    protected static String uniqueTitle(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    // ---- HTTP API helpers (state setup and verification, not the thing under test) ---------------------------

    protected final HttpResponse<String> api(String method, String path, String body) {
        return api(method, path, Map.of(), body);
    }

    protected final HttpResponse<String> api(String method, String path, Map<String, String> headers, String body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
            headers.forEach(builder::header);
            if (body == null) {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                builder.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(body));
            }
            return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException("API call failed: " + method + " " + path, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted: " + method + " " + path, e);
        }
    }

    protected final void deleteAllNotes() {
        for (long id : noteIds()) {
            api("DELETE", "/api/notes/" + id, null);
        }
    }

    protected final List<Long> noteIds() {
        JsonNode list = json.readTree(api("GET", "/api/notes", null).body());
        List<Long> ids = new ArrayList<>();
        list.forEach(n -> ids.add(n.get("id").asLong()));
        return ids;
    }

    protected final long createNote(String title, String description) {
        String body = json.writeValueAsString(Map.of("title", title, "description", description));
        // The key is mandatory on create (D-4); every API-side setup create gets its own fresh key.
        HttpResponse<String> response = api("POST", "/api/notes",
                Map.of("Idempotency-Key", UUID.randomUUID().toString()), body);
        if (response.statusCode() != 201) {
            throw new IllegalStateException("Could not create note via API: " + response.statusCode());
        }
        return json.readTree(response.body()).get("id").asLong();
    }
}
