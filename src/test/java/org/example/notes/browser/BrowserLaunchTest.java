package org.example.notes.browser;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * REQ-034, REQ-031 (D-13): each browser of the matrix launches headless and loads the page. The Playwright Chromium
 * and Firefox builds are required (a launch failure fails the test); the msedge and chrome channels are skipped with a
 * recorded reason if absent. Console errors fail the test.
 */
@Tag("browser")
class BrowserLaunchTest extends BrowserTestSupport {

    @ParameterizedTest(name = "REQ-034 launch and load the page, {0}")
    @MethodSource("org.example.notes.browser.BrowserMatrix#browsers")
    @DisplayName("REQ-034: the browser launches and loads the page")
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
