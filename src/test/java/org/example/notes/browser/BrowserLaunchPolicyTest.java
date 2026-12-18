package org.example.notes.browser;

import com.microsoft.playwright.Browser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opentest4j.TestAbortedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * REQ-034 (D-13, Q-010): proves the launch and reporting policy without starting a browser. A required browser that
 * cannot launch is a failure and never a skip; an optional one aborts the test (reported as skipped); Chromium is never
 * reported as Chrome or Edge evidence. Not tagged "browser" because it needs no browser.
 */
class BrowserLaunchPolicyTest {

    @Test
    @DisplayName("REQ-034 D-13: a required browser that fails to launch is a failure, not a skip")
    void requiredBrowserLaunchFailureFailsLoudly() {
        for (BrowserSpec spec : new BrowserSpec[] {BrowserSpec.CHROMIUM, BrowserSpec.FIREFOX}) {
            assertThat(spec.required()).isTrue();
            assertThatThrownBy(() -> BrowserMatrix.launchOrSkip(spec, () -> {
                throw new IllegalStateException("executable does not exist");
            }))
                    .isInstanceOf(IllegalStateException.class)
                    .isNotInstanceOf(TestAbortedException.class)
                    .hasMessageContaining("Required browser '" + spec.name() + "' failed to launch")
                    .hasMessageContaining("executable does not exist");
        }
    }

    @Test
    @DisplayName("REQ-034 D-13: an optional browser that fails to launch aborts the test as skipped with a reason")
    void optionalBrowserLaunchFailureAbortsTheTestAsSkipped() {
        for (BrowserSpec spec : new BrowserSpec[] {BrowserSpec.EDGE, BrowserSpec.CHROME}) {
            assertThat(spec.required()).isFalse();
            assertThatThrownBy(() -> BrowserMatrix.launchOrSkip(spec, () -> {
                throw new IllegalStateException("Chromium distribution '" + spec.channel() + "' is not found");
            }))
                    .isInstanceOf(TestAbortedException.class)
                    .hasMessageContaining("Optional browser '" + spec.name() + "' is not available")
                    .hasMessageContaining("is not found");
        }
    }

    @Test
    @DisplayName("REQ-034: a successful launch returns the browser")
    void successfulLaunchReturnsTheBrowser() {
        Browser browser = mock(Browser.class);

        assertThat(BrowserMatrix.launchOrSkip(BrowserSpec.CHROMIUM, () -> browser)).isSameAs(browser);
    }

    @Test
    @DisplayName("REQ-034 D-13: the matrix has two required and two optional browsers")
    void matrixContainsTheTwoRequiredAndTwoOptionalBrowsers() {
        assertThat(BrowserMatrix.browsers().toList()).containsExactly(BrowserSpec.CHROMIUM, BrowserSpec.FIREFOX,
                BrowserSpec.EDGE, BrowserSpec.CHROME);
        assertThat(BrowserMatrix.browsers().filter(BrowserSpec::required).count()).isEqualTo(2);
    }

    @Test
    @DisplayName("REQ-034 D-13: Chromium is never Chrome or Edge evidence; only the channels are")
    void chromiumIsNeverReportedAsChromeOrEdge() {
        assertThat(BrowserSpec.CHROMIUM.evidence()).isEqualTo(BrowserSpec.Evidence.CHROMIUM_ENGINE_ONLY);
        assertThat(BrowserSpec.CHROME.evidence()).isEqualTo(BrowserSpec.Evidence.CHROME);
        assertThat(BrowserSpec.EDGE.evidence()).isEqualTo(BrowserSpec.Evidence.EDGE);
        assertThat(BrowserSpec.FIREFOX.evidence()).isEqualTo(BrowserSpec.Evidence.FIREFOX);
        assertThat(BrowserMatrix.browsers().filter(s -> s.evidence() == BrowserSpec.Evidence.CHROME)).hasSize(1)
                .allMatch(s -> "chrome".equals(s.channel()));
        assertThat(BrowserMatrix.browsers().filter(s -> s.evidence() == BrowserSpec.Evidence.EDGE)).hasSize(1)
                .allMatch(s -> "msedge".equals(s.channel()));
    }

    @Test
    @DisplayName("REQ-034 D-13: the report has one line per entry, ran or skipped, with the evidence it counts for")
    void reportLinesStateRanOrSkippedAndTheEvidence() {
        String chromium = BrowserReport.ranLine(BrowserSpec.CHROMIUM, "1.0");
        String chromeSkipped = BrowserReport.skippedLine(BrowserSpec.CHROME, "Chromium distribution 'chrome' is not found");

        assertThat(chromium).startsWith("BROWSER-REPORT ran name=chromium")
                .contains("evidence=CHROMIUM_ENGINE_ONLY").doesNotContain("evidence=CHROME ")
                .doesNotContain("evidence=EDGE");
        assertThat(chromeSkipped).startsWith("BROWSER-REPORT skipped name=chrome")
                .contains("evidence=CHROME").contains("reason=Chromium distribution 'chrome' is not found");
    }
}
