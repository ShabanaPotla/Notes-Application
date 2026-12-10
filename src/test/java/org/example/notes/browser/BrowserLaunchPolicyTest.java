package org.example.notes.browser;

import com.microsoft.playwright.Browser;
import org.junit.jupiter.api.Test;
import org.opentest4j.TestAbortedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Proves the launch policy without starting a browser: a required browser that cannot launch is a failure and never
 * a skip; an optional one aborts the test (reported as skipped). Not tagged "browser" because it needs no browser.
 */
class BrowserLaunchPolicyTest {

    @Test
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
    void optionalBrowserLaunchFailureAbortsTheTestAsSkipped() {
        for (BrowserSpec spec : new BrowserSpec[] {BrowserSpec.EDGE, BrowserSpec.CHROME}) {
            assertThat(spec.required()).isFalse();
            assertThatThrownBy(() -> BrowserMatrix.launchOrSkip(spec, () -> {
                throw new IllegalStateException("Chromium distribution '" + spec.channel() + "' is not found");
            }))
                    .isInstanceOf(TestAbortedException.class)
                    .hasMessageContaining("Optional browser '" + spec.name() + "' is not available");
        }
    }

    @Test
    void successfulLaunchReturnsTheBrowser() {
        Browser browser = mock(Browser.class);

        assertThat(BrowserMatrix.launchOrSkip(BrowserSpec.CHROMIUM, () -> browser)).isSameAs(browser);
    }

    @Test
    void matrixContainsTheTwoRequiredAndTwoOptionalBrowsers() {
        assertThat(BrowserMatrix.browsers().toList()).containsExactly(BrowserSpec.CHROMIUM, BrowserSpec.FIREFOX,
                BrowserSpec.EDGE, BrowserSpec.CHROME);
        assertThat(BrowserMatrix.browsers().filter(BrowserSpec::required).count()).isEqualTo(2);
    }
}
