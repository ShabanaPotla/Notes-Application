package org.example.notes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cheap static guards for the UI files (REQ-007, REQ-026, REQ-029, Q-002, architecture section 9). They are guards
 * only: the behaviour is evidenced by the Playwright tests, and REQ-029 (usability) is reviewed qualitatively (Q-012).
 */
class StaticUiGuardTest {

    private static final List<String> FILES = List.of("index.html", "app.js", "style.css");

    private static String read(String name) throws IOException {
        try (var in = new ClassPathResource("static/" + name).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("REQ-031 SEC: no inline event handler attributes")
    void noInlineEventHandlerAttributes() throws IOException {
        assertThat(read("index.html"))
                .doesNotContainPattern(Pattern.compile("\\son[a-z]+\\s*=", Pattern.CASE_INSENSITIVE));
    }

    @Test
    @DisplayName("REQ-031 SEC: no inline script body and every script tag has a source")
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
    @DisplayName("REQ-031 SEC: no inline style attributes or style blocks")
    void noInlineStyleAttributesOrStyleBlocks() throws IOException {
        String html = read("index.html");
        assertThat(html).doesNotContainPattern(Pattern.compile("\\sstyle\\s*=", Pattern.CASE_INSENSITIVE));
        assertThat(html).doesNotContainIgnoringCase("<style");
    }

    @Test
    @DisplayName("REQ-031 SEC: no innerHTML or other HTML-writing calls in app.js")
    void noInnerHtmlOrDocumentWrite() throws IOException {
        String js = read("app.js");
        assertThat(js).doesNotContain("innerHTML").doesNotContain("outerHTML").doesNotContain("insertAdjacentHTML")
                .doesNotContain("document.write").doesNotContain("eval(");
    }

    @Test
    @DisplayName("REQ-034: app.js is strict-mode plain JavaScript in an IIFE, no framework")
    void appScriptIsStrictModeIife() throws IOException {
        String js = read("app.js");
        assertThat(js.stripLeading()).startsWith("\"use strict\";");
        assertThat(js).contains("(function () {").contains("})();");
    }

    @Test
    @DisplayName("REQ-034 CON-005: no external URLs in any UI file")
    void noExternalUrlsInAnyUiFile() throws IOException {
        for (String file : FILES) {
            assertThat(read(file)).as(file).doesNotContain("http://").doesNotContain("https://")
                    .doesNotContain("//cdn");
        }
    }

    @Test
    @DisplayName("REQ-019 BR-003: delete asks for confirmation")
    void deleteAsksForConfirmation() throws IOException {
        assertThat(read("app.js")).contains("window.confirm(\"Delete this note?\")");
    }

    @Test
    @DisplayName("REQ-029: list buttons get an aria-label that includes the note title, set as an attribute")
    void listButtonsHaveAccessibleNamesWithTheTitle() throws IOException {
        String js = read("app.js");
        assertThat(js).contains("setAttribute(\"aria-label\", ariaLabel)")
                .contains("\"View note: \" + note.title")
                .contains("\"Edit note: \" + note.title")
                .contains("\"Delete note: \" + note.title");
    }

    @Test
    @DisplayName("REQ-012 REQ-028: the Edit pre-fill ignores stale responses and locks the form while it loads")
    void editPrefillGuardsAgainstStaleResponses() throws IOException {
        String js = read("app.js");
        assertThat(js).contains("const token = ++editSeq;").contains("token !== editSeq")
                .contains("setLoadingEdit(true)");
    }

    @Test
    @DisplayName("REQ-009: the empty-state text is present")
    void emptyStateTextIsPresent() throws IOException {
        assertThat(read("index.html")).contains("No notes yet. Create your first note.");
    }

    @Test
    @DisplayName("Q-004 REQ-029: input limits of 100 and 1000 match the validation rules")
    void inputLimitsMatchTheValidationRules() throws IOException {
        String html = read("index.html");
        assertThat(html).containsPattern("id=\"title\"[^>]*maxlength=\"100\"");
        assertThat(html).containsPattern("id=\"description\"[^>]*maxlength=\"1000\"");
    }

    @Test
    @DisplayName("REQ-026: each field has its own message slot")
    void eachFieldHasItsOwnMessageSlot() throws IOException {
        String html = read("index.html");
        assertThat(html).containsPattern("id=\"title-error\"[^>]*class=\"field-error\"");
        assertThat(html).containsPattern("id=\"description-error\"[^>]*class=\"field-error\"");
        assertThat(read("app.js")).contains("fieldErrors");
    }

    @Test
    @DisplayName("REQ-034: the page references its script and stylesheet")
    void pageReferencesItsScriptAndStylesheet() throws IOException {
        String html = read("index.html");
        assertThat(html).contains("href=\"/style.css\"").contains("src=\"/app.js\"");
    }

    @Test
    @DisplayName("REQ-029: the error area is an alert region")
    void errorAreaIsAnAlertRegion() throws IOException {
        assertThat(read("index.html")).contains("role=\"alert\"");
    }

    @Test
    @DisplayName("REQ-003 REQ-015 REQ-022 REQ-029: success text has its own status region, separate from the alert")
    void successAreaIsAStatusRegionSeparateFromTheAlertRegion() throws IOException {
        String html = read("index.html");

        var status = Pattern.compile("<[a-z]+\\b[^>]*\\bid=\"status\"[^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        assertThat(status.find()).as("element with id=status").isTrue();
        assertThat(status.group()).contains("role=\"status\"").doesNotContain("role=\"alert\"")
                .doesNotContainPattern(Pattern.compile("\\sstyle\\s*=", Pattern.CASE_INSENSITIVE));

        var alert = Pattern.compile("<[a-z]+\\b[^>]*\\bid=\"alert\"[^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        assertThat(alert.find()).as("element with id=alert").isTrue();
        assertThat(alert.group()).contains("role=\"alert\"").doesNotContain("role=\"status\"");
        assertThat(html.split("role=\"alert\"", -1).length - 1).as("alert regions").isEqualTo(1);
    }

    @Test
    @DisplayName("REQ-007 Q-002: list entries render the title only")
    void listEntriesRenderTheTitleOnly() throws IOException {
        String js = read("app.js");
        int start = js.indexOf("function renderNotes");
        int end = js.indexOf("async function loadNotes");
        assertThat(start).isGreaterThanOrEqualTo(0);
        assertThat(end).isGreaterThan(start);

        String renderer = js.substring(start, end);
        assertThat(renderer).contains("note.title").doesNotContain("description");
    }

    @Test
    @DisplayName("REQ-005: a create sends the Idempotency-Key header")
    void createSendsTheIdempotencyKeyHeader() throws IOException {
        assertThat(read("app.js")).contains("\"Idempotency-Key\"").contains("crypto.randomUUID");
    }

    @Test
    @DisplayName("Q-002 REQ-007: no timestamp, search or paging UI")
    void noTimestampSearchOrPagingUi() throws IOException {
        for (String file : List.of("index.html", "app.js")) {
            assertThat(read(file).toLowerCase()).as(file)
                    .doesNotContain("search").doesNotContain("pagination").doesNotContain("timestamp")
                    .doesNotContain("created_at").doesNotContain("<time").doesNotContain("tolocale")
                    .doesNotContain("new date(");
        }
    }
}
