package org.example.notes;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cheap static guards for the UI files (REQ-008, AD-16). They are guards only: the behaviour of BR-005 and BR-006 is
 * evidenced by the Playwright tests, not by these checks.
 */
class StaticUiGuardTest {

    private static final List<String> FILES = List.of("index.html", "app.js", "style.css");

    private static String read(String name) throws IOException {
        try (var in = new ClassPathResource("static/" + name).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void noInlineEventHandlerAttributes() throws IOException {
        assertThat(read("index.html")).doesNotContainPattern(Pattern.compile("\\son[a-z]+\\s*=", Pattern.CASE_INSENSITIVE));
    }

    @Test
    void noInlineScriptBodiesAndEveryScriptTagHasASource() throws IOException {
        String html = read("index.html");
        var matcher = Pattern.compile("<script\\b([^>]*)>(.*?)</script>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
                .matcher(html);
        int scripts = 0;
        while (matcher.find()) {
            scripts++;
            assertThat(matcher.group(1)).contains("src=");
            assertThat(matcher.group(2)).isBlank();
        }
        assertThat(scripts).isGreaterThan(0);
    }

    @Test
    void noInlineStyleAttributesOrStyleBlocks() throws IOException {
        String html = read("index.html");
        assertThat(html).doesNotContainPattern(Pattern.compile("\\sstyle\\s*=", Pattern.CASE_INSENSITIVE));
        assertThat(html).doesNotContainIgnoringCase("<style");
    }

    @Test
    void noInnerHtmlOrDocumentWrite() throws IOException {
        String js = read("app.js");
        assertThat(js).doesNotContain("innerHTML").doesNotContain("outerHTML").doesNotContain("insertAdjacentHTML")
                .doesNotContain("document.write").doesNotContain("eval(");
    }

    @Test
    void noExternalUrlsInAnyUiFile() throws IOException {
        for (String file : FILES) {
            assertThat(read(file)).as(file).doesNotContain("http://").doesNotContain("https://")
                    .doesNotContain("//cdn");
        }
    }

    @Test
    void deleteAsksForConfirmation() throws IOException {
        assertThat(read("app.js")).contains("window.confirm(\"Delete this note?\")");
    }

    @Test
    void emptyStateTextIsPresent() throws IOException {
        assertThat(read("index.html")).contains("No notes yet. Create your first note.");
    }

    @Test
    void inputLimitsMatchTheValidationRules() throws IOException {
        String html = read("index.html");
        assertThat(html).containsPattern("id=\"title\"[^>]*maxlength=\"100\"");
        assertThat(html).containsPattern("id=\"description\"[^>]*maxlength=\"1000\"");
    }

    @Test
    void pageReferencesItsScriptAndStylesheet() throws IOException {
        String html = read("index.html");
        assertThat(html).contains("href=\"/style.css\"").contains("src=\"/app.js\"");
    }

    @Test
    void errorAreaIsAnAlertRegion() throws IOException {
        assertThat(read("index.html")).contains("role=\"alert\"");
    }

    @Test
    void searchPagingAndTimestampElementsArePresent() throws IOException {
        String html = read("index.html");
        char q = (char) 34;
        for (String id : List.of("search", "search-clear", "result-count", "pager", "page-prev", "page-next",
                "page-label", "page-size", "detail-created", "detail-updated")) {
            assertThat(html).as(id).contains("id=" + q + id + q);
        }
        assertThat(html).contains("aria-live=" + q + "polite" + q);
    }

    @Test
    void scriptReadsTotalCountHeaderAndRendersTimestamps() throws IOException {
        String js = read("app.js");
        assertThat(js).contains("X-Total-Count").contains("createdAt").contains("updatedAt");
    }
}
