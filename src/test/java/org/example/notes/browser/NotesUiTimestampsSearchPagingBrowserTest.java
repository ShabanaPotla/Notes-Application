package org.example.notes.browser;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * UI evidence for REQ-002 (created and updated times) and REQ-003 (server-side search, result count, paging):
 * UI-002.1 to UI-002.3 and UI-003.1 to UI-003.4. Web-first assertions only; exact times are never asserted.
 */
@Tag("browser")
class NotesUiTimestampsSearchPagingBrowserTest extends BrowserTestSupport {

    private static final String MATRIX = "org.example.notes.browser.BrowserMatrix#browsers";
    private static final Pattern ISO_INSTANT = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}T.*Z");

    @BeforeEach
    void cleanState() {
        deleteAllNotes();
    }

    private static Locator items(Page page) {
        return page.locator("#notes li");
    }

    private static Locator button(Locator scope, String name) {
        return scope.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(name).setExact(true));
    }

    private void seed(int count) {
        for (int i = 1; i <= count; i++) {
            createNote("note-" + String.format("%02d", i), i % 2 == 0 ? "even body" : "odd body");
        }
    }

    @ParameterizedTest(name = "UI-002.1 each note shows Created and Updated times, {0}")
    @MethodSource(MATRIX)
    void everyNoteShowsCreatedAndUpdatedTimes(BrowserSpec spec) {
        String title = uniqueTitle("times");
        createNote(title, "body");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            Locator item = items(page).first();
            assertThat(item).containsText(title);
            assertThat(item.locator(".note-time").nth(0)).containsText("Created:");
            assertThat(item.locator(".note-time").nth(1)).containsText("Updated:");
            assertThat(item.locator("time.note-created")).hasAttribute("datetime", ISO_INSTANT);
            assertThat(item.locator("time.note-updated")).hasAttribute("datetime", ISO_INSTANT);
            assertThat(item.locator("time.note-created")).not().hasText("");
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "UI-002.2 details panel shows both times, {0}")
    @MethodSource(MATRIX)
    void detailsPanelShowsBothTimes(BrowserSpec spec) {
        createNote(uniqueTitle("detail-times"), "body");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            button(items(page).first(), "View").click();

            assertThat(page.locator("#detail")).isVisible();
            assertThat(page.locator("#detail-created")).hasAttribute("datetime", ISO_INSTANT);
            assertThat(page.locator("#detail-updated")).hasAttribute("datetime", ISO_INSTANT);
            assertThat(page.locator("#detail-created")).not().hasText("");
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "UI-002.3 editing refreshes the Updated time and keeps Created, {0}")
    @MethodSource(MATRIX)
    void editingRefreshesUpdatedTimeWithoutReload(BrowserSpec spec) throws InterruptedException {
        createNote(uniqueTitle("edit-times"), "body");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            Locator created = items(page).first().locator("time.note-created");
            Locator updated = items(page).first().locator("time.note-updated");
            assertThat(created).hasAttribute("datetime", ISO_INSTANT);
            String createdBefore = created.getAttribute("datetime");
            String updatedBefore = updated.getAttribute("datetime");

            Thread.sleep(50); // the server clock must move forward between create and update
            button(items(page).first(), "Edit").click();
            page.locator("#description").fill("changed body");
            button(page.locator("#note-form"), "Save").click();

            assertThat(items(page).first()).containsText("changed body");
            assertThat(items(page).first().locator("time.note-created")).hasAttribute("datetime", createdBefore);
            assertThat(items(page).first().locator("time.note-updated"))
                    .not().hasAttribute("datetime", updatedBefore);
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "UI-003.2/3 count, page label and paging controls, {0}")
    @MethodSource(MATRIX)
    void countAndPagingControlsAreVisibleAndWork(BrowserSpec spec) {
        seed(12);
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            assertThat(page.locator("#result-count")).hasText("Showing 1-10 of 12 notes");
            assertThat(page.locator("#page-label")).hasText("Page 1 of 2");
            assertThat(items(page)).hasCount(10);
            assertThat(button(page.locator("#pager"), "Previous")).isDisabled();
            assertThat(button(page.locator("#pager"), "Next")).isEnabled();

            button(page.locator("#pager"), "Next").click();

            assertThat(page.locator("#result-count")).hasText("Showing 11-12 of 12 notes");
            assertThat(page.locator("#page-label")).hasText("Page 2 of 2");
            assertThat(items(page)).hasCount(2);
            assertThat(button(page.locator("#pager"), "Next")).isDisabled();
            assertThat(button(page.locator("#pager"), "Previous")).isEnabled();
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "UI-003.3 page size selector, {0}")
    @MethodSource(MATRIX)
    void pageSizeSelectorChangesThePage(BrowserSpec spec) {
        seed(12);
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            assertThat(items(page)).hasCount(10);

            page.locator("#page-size").selectOption("5");

            assertThat(items(page)).hasCount(5);
            assertThat(page.locator("#page-label")).hasText("Page 1 of 3");
            assertThat(page.locator("#result-count")).hasText("Showing 1-5 of 12 notes");

            page.locator("#page-size").selectOption("25");

            assertThat(items(page)).hasCount(12);
            assertThat(page.locator("#page-label")).hasText("Page 1 of 1");
            assertThat(button(page.locator("#pager"), "Next")).isDisabled();
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "UI-003.1/2/4 search by server, count, reset to page 1, clear, {0}")
    @MethodSource(MATRIX)
    void searchShowsCountResetsPageAndClears(BrowserSpec spec) {
        seed(12);
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            button(page.locator("#pager"), "Next").click();
            assertThat(page.locator("#page-label")).hasText("Page 2 of 2");

            page.locator("#search").fill("even");

            assertThat(page.locator("#result-count"))
                    .hasText(Pattern.compile("Showing 1-6 of 6 notes matching .even."));
            assertThat(items(page)).hasCount(6);
            assertThat(page.locator("#page-label")).hasText("Page 1 of 1");

            page.locator("#search").fill("zzz-no-match");

            assertThat(page.locator("#result-count")).hasText(Pattern.compile("No notes match .zzz-no-match.."));
            assertThat(items(page)).hasCount(0);
            assertThat(page.locator("#empty-state")).isHidden();

            page.locator("#search-clear").click();

            assertThat(page.locator("#search")).hasValue("");
            assertThat(page.locator("#result-count")).hasText("Showing 1-10 of 12 notes");
            assertThat(items(page)).hasCount(10);
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "UI-003.4 deleting the last note of a page moves back, {0}")
    @MethodSource(MATRIX)
    void deletingTheLastNoteOfThePageMovesToThePreviousPage(BrowserSpec spec) {
        seed(11);
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.onDialog(dialog -> dialog.accept());
            page.navigate(baseUrl());
            button(page.locator("#pager"), "Next").click();
            assertThat(items(page)).hasCount(1);

            button(items(page).first(), "Delete").click();

            assertThat(page.locator("#page-label")).hasText("Page 1 of 1");
            assertThat(items(page)).hasCount(10);
            assertThat(page.locator("#result-count")).hasText("Showing 1-10 of 10 notes");
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "UI-003.4 creating a note shows it on page 1, {0}")
    @MethodSource(MATRIX)
    void creatingANoteShowsItOnTheFirstPage(BrowserSpec spec) {
        seed(11);
        String title = uniqueTitle("fresh");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            button(page.locator("#pager"), "Next").click();
            assertThat(page.locator("#page-label")).hasText("Page 2 of 2");

            page.locator("#title").fill(title);
            page.locator("#description").fill("new body");
            button(page.locator("#note-form"), "Save").click();

            assertThat(page.locator("#page-label")).hasText("Page 1 of 2");
            assertThat(items(page).first()).containsText(title);
            assertThat(page.locator("#result-count")).hasText("Showing 1-10 of 12 notes");
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "empty database shows the first-use hint and 0 notes, {0}")
    @MethodSource(MATRIX)
    void emptyDatabaseShowsHintAndZeroCount(BrowserSpec spec) {
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(page.locator("#result-count")).hasText("0 notes");
            assertThat(page.locator("#pager")).isHidden();
            session.assertNoBrowserErrors();
        }
    }
}
