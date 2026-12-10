package org.example.notes.browser;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * REQ-013, 18.3: each browser of the matrix launches headless and loads the page. Chromium and Firefox are required
 * (a launch failure fails the test); the msedge and chrome channels are skipped with a recorded reason if absent.
 */
@Tag("browser")
class BrowserLaunchTest extends BrowserTestSupport {

    @ParameterizedTest(name = "{0}")
    @MethodSource("org.example.notes.browser.BrowserMatrix#browsers")
    void browserLaunchesAndLoadsThePage(BrowserSpec spec) {
        try (BrowserSession session = session(spec)) {
            Page page = session.page;

            page.navigate(baseUrl());

            assertThat(page).hasTitle("Notes");
            assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Notes").setLevel(1)))
                    .isVisible();
            session.assertNoBrowserErrors();
        }
    }
}
