package org.example.notes.browser;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitUntilState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Behavioural UI evidence in real browsers (REQ-002, REQ-003, REQ-004, REQ-005, REQ-006 UI, REQ-012, REQ-013,
 * BR-004, BR-005, BR-006). Scenarios S1 to S9 of architecture 18.3, run on every browser of the matrix.
 * Web-first assertions only, no sleeps.
 */
@Tag("browser")
class NotesUiBrowserTest extends BrowserTestSupport {

    private static final String MATRIX = "org.example.notes.browser.BrowserMatrix#browsers";

    @BeforeEach
    void cleanState() {
        deleteAllNotes();
    }

    private static Locator items(Page page) {
        return page.locator("#notes li");
    }

    private static Locator itemWithTitle(Page page, String title) {
        return items(page).filter(new Locator.FilterOptions().setHasText(title));
    }

    private static Locator button(Locator scope, String name) {
        return scope.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(name).setExact(true));
    }

    // fill() types the text and so honours maxlength; this sets the value as a paste or edited DOM would.
    private static void setValueBypassingMaxlength(Page page, String selector, String value) {
        page.locator(selector).evaluate("(el, v) => { el.value = v; }", value);
    }

    private static void fillForm(Page page, String title, String description) {
        page.locator("#title").fill(title);
        page.locator("#description").fill(description);
    }

    // ---- S1 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S1 empty state, {0}")
    @MethodSource(MATRIX)
    void s1EmptyStateIsShownOnlyAfterASuccessfulEmptyList(BrowserSpec spec) {
        // Not while loading: hold the list response.
        try (BrowserSession loading = session(spec)) {
            AtomicReference<Route> held = new AtomicReference<>();
            loading.page.route("**/api/notes*", held::set);
            loading.page.navigate(baseUrl(), new Page.NavigateOptions().setWaitUntil(WaitUntilState.COMMIT));
            loading.page.waitForCondition(() -> held.get() != null);

            assertThat(loading.page.locator("#empty-state")).isHidden();

            held.get().resume();
            assertThat(loading.page.locator("#empty-state")).isVisible();
            assertThat(loading.page.locator("#empty-state")).hasText("No notes yet. Create your first note.");
            loading.assertNoBrowserErrors();
        }

        // Shown after a successful empty list, with no notes listed.
        try (BrowserSession ok = session(spec)) {
            ok.page.navigate(baseUrl());

            assertThat(ok.page.locator("#empty-state")).isVisible();
            assertThat(items(ok.page)).hasCount(0);
            ok.assertNoBrowserErrors();
        }

        // Not on error: the list request fails with a 500.
        try (BrowserSession failing = session(spec)) {
            failing.page.route("**/api/notes*", route -> route.fulfill(new Route.FulfillOptions()
                    .setStatus(500)
                    .setContentType("application/json")
                    .setBody("{\"status\":500,\"error\":\"Internal Server Error\","
                            + "\"message\":\"Internal server error\",\"fieldErrors\":[]}")));
            failing.page.navigate(baseUrl());

            assertThat(failing.page.locator("#alert")).isVisible();
            assertThat(failing.page.locator("#alert")).containsText("Internal server error");
            assertThat(failing.page.locator("#empty-state")).isHidden();
        }
    }

    // ---- S2 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S2 create, {0}")
    @MethodSource(MATRIX)
    void s2CreateAValidNoteAndSeeItListed(BrowserSpec spec) {
        String title = uniqueTitle("created");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            fillForm(page, title, "Body of the note");
            button(page.locator("#note-form"), "Save").click();

            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(itemWithTitle(page, title)).containsText("Body of the note");
            assertThat(page.locator("#empty-state")).isHidden();
            assertThat(page.locator("#title")).hasValue("");
            assertThat(page.locator("#description")).hasValue("");
            assertThat(page.locator("#alert")).isHidden();
            session.assertNoBrowserErrors();
        }
    }

    // ---- ENH-002 client-side filtering (new scenario) ----------------------------------------------------

    @ParameterizedTest(name = "ENH-002 filter and clear restores full list (API-seeded), {0}")
    @MethodSource(MATRIX)
    void enh002ClientSideFilteringAndClearRestoresListApiSeeded(BrowserSpec spec) {
        String title1 = uniqueTitle("filter-api-1");
        String title2 = uniqueTitle("filter-api-2");

        createNote(title1, "alpha description");
        createNote(title2, "bravo description");

        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            assertThat(items(page)).hasCount(2);
            assertThat(itemWithTitle(page, title1)).hasCount(1);
            assertThat(itemWithTitle(page, title2)).hasCount(1);

            // Match only the first note by description substring.
            page.locator("#search").fill("alpha");

            assertThat(items(page)).hasCount(1);
            assertThat(itemWithTitle(page, title1)).hasCount(1);
            assertThat(itemWithTitle(page, title2)).hasCount(0);

            page.locator("#search").fill("");

            assertThat(items(page)).hasCount(2);
            assertThat(itemWithTitle(page, title1)).hasCount(1);
            assertThat(itemWithTitle(page, title2)).hasCount(1);
            session.assertNoBrowserErrors();
        }
    }

    // ---- S3 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S3 invalid input, {0}")
    @MethodSource(MATRIX)
    void s3InvalidInputShowsTheFieldMessageAndKeepsTheTypedValues(BrowserSpec spec) {
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            Locator save = button(page.locator("#note-form"), "Save");
            Locator alert = page.locator("#alert");

            // Whitespace-only title.
            fillForm(page, "   ", "kept description");
            save.click();
            assertThat(alert).isVisible();
            assertThat(alert).containsText("title must not be blank");
            assertThat(page.locator("#title")).hasValue("   ");
            assertThat(page.locator("#description")).hasValue("kept description");

            // Blank description.
            fillForm(page, "kept title", "");
            save.click();
            assertThat(alert).containsText("description must not be blank");
            assertThat(page.locator("#title")).hasValue("kept title");

            assertThat(page.locator("#title")).hasAttribute("maxlength", "100");
            assertThat(page.locator("#description")).hasAttribute("maxlength", "1000");

            // Over-length title (101 characters).
            String longTitle = "t".repeat(101);
            setValueBypassingMaxlength(page, "#title", longTitle);
            page.locator("#description").fill("d");
            save.click();
            assertThat(alert).containsText("title must be at most 100 characters");
            assertThat(page.locator("#title")).hasValue(longTitle);

            // Over-length description (1001 characters).
            String longDescription = "d".repeat(1001);
            page.locator("#title").fill("ok");
            setValueBypassingMaxlength(page, "#description", longDescription);
            save.click();
            assertThat(alert).containsText("description must be at most 1000 characters");
            assertThat(page.locator("#description")).hasValue(longDescription);

            assertThat(save).isEnabled();
            assertThat(items(page)).hasCount(0);
            assertThat(noteIds()).isEmpty();
            session.assertNoBrowserErrors(400);
        }
    }

    // ---- S4 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S4 view, {0}")
    @MethodSource(MATRIX)
    void s4ViewShowsTheDetailPanel(BrowserSpec spec) {
        String title = uniqueTitle("viewed");
        createNote(title, "Detail text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            assertThat(page.locator("#detail")).isHidden();

            button(itemWithTitle(page, title), "View").click();

            assertThat(page.locator("#detail")).isVisible();
            assertThat(page.locator("#detail-title")).hasText(title);
            assertThat(page.locator("#detail-description")).hasText("Detail text");
            session.assertNoBrowserErrors();
        }
    }

    // ---- S5 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S5 edit, {0}")
    @MethodSource(MATRIX)
    void s5EditChangesTheListedNote(BrowserSpec spec) {
        String title = uniqueTitle("before");
        String newTitle = uniqueTitle("after");
        long id = createNote(title, "old text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(page.locator("#description")).hasValue("old text");

            fillForm(page, newTitle, "new text");
            button(page.locator("#note-form"), "Save").click();

            assertThat(itemWithTitle(page, newTitle)).hasCount(1);
            assertThat(itemWithTitle(page, newTitle)).containsText("new text");
            assertThat(itemWithTitle(page, title)).hasCount(0);
            assertThat(items(page)).hasCount(1);
            assertThat(page.locator("#form-heading")).hasText("New note");
            assertThat(api("GET", "/api/notes/" + id, null).body()).contains(newTitle).contains("new text");
            session.assertNoBrowserErrors();
        }
    }

    // ---- S6 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S6 delete, {0}")
    @MethodSource(MATRIX)
    void s6DeleteAsksForConfirmationAndSendsNoRequestWhenDismissed(BrowserSpec spec) {
        String title = uniqueTitle("keep");
        long id = createNote(title, "stays");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> dialogs = new ArrayList<>();
            page.onDialog(dialog -> {
                dialogs.add(dialog.type() + ":" + dialog.message());
                dialog.dismiss();
            });
            page.navigate(baseUrl());

            button(itemWithTitle(page, title), "Delete").click();
            page.waitForLoadState(LoadState.NETWORKIDLE);

            assertThat(dialogs).containsExactly("confirm:Delete this note?");
            assertThat(session.requestCount("DELETE", "/api/notes/")).isZero();
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(api("GET", "/api/notes/" + id, null).statusCode()).isEqualTo(200);
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "S6 delete accepted, {0}")
    @MethodSource(MATRIX)
    void s6DeleteSendsExactlyOneRequestWhenAcceptedAndShowsTheEmptyStateAgain(BrowserSpec spec) {
        String title = uniqueTitle("remove");
        long id = createNote(title, "goes away");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> dialogs = new ArrayList<>();
            AtomicBoolean accept = new AtomicBoolean(true);
            page.onDialog(dialog -> {
                dialogs.add(dialog.type() + ":" + dialog.message());
                if (accept.get()) {
                    dialog.accept();
                } else {
                    dialog.dismiss();
                }
            });
            page.navigate(baseUrl());

            button(itemWithTitle(page, title), "Delete").click();

            assertThat(itemWithTitle(page, title)).hasCount(0);
            assertThat(dialogs).containsExactly("confirm:Delete this note?");
            assertThat(session.requestCount("DELETE", "/api/notes/" + id)).isEqualTo(1);
            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(api("GET", "/api/notes/" + id, null).statusCode()).isEqualTo(404);
            session.assertNoBrowserErrors(404);
        }
    }

    // ---- S7 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S7 deleted elsewhere, {0}")
    @MethodSource(MATRIX)
    void s7NoteDeletedElsewhereGivesANotFoundMessageAndRefreshesTheList(BrowserSpec spec) {
        String title = uniqueTitle("vanishing");
        long id = createNote(title, "x");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            assertThat(itemWithTitle(page, title)).hasCount(1);

            assertThat(api("DELETE", "/api/notes/" + id, null).statusCode()).isEqualTo(204);
            button(itemWithTitle(page, title), "View").click();

            assertThat(page.locator("#alert")).isVisible();
            assertThat(page.locator("#alert")).containsText("Note " + id + " not found");
            assertThat(itemWithTitle(page, title)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(page.locator("#detail")).isHidden();
            session.assertNoBrowserErrors(404);
        }
    }

    // ---- S8 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S8 no browser errors, {0}")
    @MethodSource(MATRIX)
    void s8HappyPathProducesNoConsoleErrorPageErrorOrFailedRequest(BrowserSpec spec) {
        String title = uniqueTitle("clean");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.onDialog(dialog -> dialog.accept());
            page.navigate(baseUrl());
            assertThat(page.locator("#empty-state")).isVisible();

            fillForm(page, title, "text");
            button(page.locator("#note-form"), "Save").click();
            assertThat(itemWithTitle(page, title)).hasCount(1);

            button(itemWithTitle(page, title), "View").click();
            assertThat(page.locator("#detail-title")).hasText(title);

            button(itemWithTitle(page, title), "Edit").click();
            fillForm(page, title + "-2", "text 2");
            button(page.locator("#note-form"), "Save").click();
            assertThat(itemWithTitle(page, title + "-2")).hasCount(1);

            button(itemWithTitle(page, title + "-2"), "Delete").click();
            assertThat(items(page)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            page.waitForLoadState(LoadState.NETWORKIDLE);

            // A Content-Security-Policy violation (inline script, external resource) would be a console error.
            session.assertNoBrowserErrors();
        }
    }

    // ---- S9 ----------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "S9 double click Save, {0}")
    @MethodSource(MATRIX)
    void s9DoubleClickingSaveCreatesExactlyOneNote(BrowserSpec spec) {
        String title = uniqueTitle("double");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            fillForm(page, title, "once");

            button(page.locator("#note-form"), "Save").dblclick();

            assertThat(itemWithTitle(page, title)).hasCount(1);
            page.waitForLoadState(LoadState.NETWORKIDLE);
            assertThat(session.requestCount("POST", "/api/notes")).isEqualTo(1);
            assertThat(noteIds()).hasSize(1);
            assertThat(items(page)).hasCount(1);
            session.assertNoBrowserErrors();
        }
    }

    // ---- ENH-002 client-side filtering --------------------------------------------------------------------

    @ParameterizedTest(name = "ENH-002 filter and clear restores full list, {0}")
    @MethodSource(MATRIX)
    void enh002ClientSideFilteringAndClearRestoresList(BrowserSpec spec) {
        String title1 = uniqueTitle("filter-match");
        String title2 = uniqueTitle("filter-other");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            fillForm(page, title1, "first description");
            button(page.locator("#note-form"), "Save").click();
            assertThat(itemWithTitle(page, title1)).hasCount(1);

            fillForm(page, title2, "second description");
            button(page.locator("#note-form"), "Save").click();
            assertThat(itemWithTitle(page, title2)).hasCount(1);

            page.locator("#search").fill(title1);

            assertThat(items(page)).hasCount(1);
            assertThat(itemWithTitle(page, title1)).hasCount(1);
            assertThat(itemWithTitle(page, title2)).hasCount(0);

            page.locator("#search").fill("");

            assertThat(items(page)).hasCount(2);
            assertThat(itemWithTitle(page, title1)).hasCount(1);
            assertThat(itemWithTitle(page, title2)).hasCount(1);
            session.assertNoBrowserErrors();
        }
    }

    // ---- stored XSS ----------------------------------------------------------------------------------------

    @ParameterizedTest(name = "HTML-looking text is shown as text, {0}")
    @MethodSource(MATRIX)
    void htmlLookingTitleIsDisplayedAsText(BrowserSpec spec) {
        String marker = uniqueTitle("xss");
        String title = "<b>" + marker + "</b>";
        createNote(title, "<img src=x onerror=\"document.title='hacked'\">");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            assertThat(itemWithTitle(page, marker)).hasCount(1);
            assertThat(itemWithTitle(page, marker).locator(".note-title")).hasText(title);
            assertThat(page.locator("#notes b")).hasCount(0);
            assertThat(page.locator("#notes img")).hasCount(0);
            assertThat(page).hasTitle("Notes");

            button(itemWithTitle(page, marker), "View").click();
            assertThat(page.locator("#detail-title")).hasText(title);
            assertThat(page.locator("#detail b")).hasCount(0);
            assertThat(page).hasTitle("Notes");
            session.assertNoBrowserErrors();
        }
    }

    // ---- failed delete keeps the UI state (code review F-01, F-02) ------------------------------------------

    private void failedDeleteKeepsDetailAndEditForm(BrowserSpec spec, boolean networkFailure) {
        String title = uniqueTitle("survivor");
        long id = createNote(title, "still here");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.onDialog(dialog -> dialog.accept());
            page.route("**/api/notes/" + id, route -> {
                if (!"DELETE".equals(route.request().method())) {
                    route.resume();
                } else if (networkFailure) {
                    route.abort();
                } else {
                    route.fulfill(new Route.FulfillOptions().setStatus(500).setContentType("application/json")
                            .setBody("{\"status\":500,\"error\":\"Internal Server Error\","
                                    + "\"message\":\"Internal server error\",\"fieldErrors\":[]}"));
                }
            });
            page.navigate(baseUrl());
            button(itemWithTitle(page, title), "View").click();
            assertThat(page.locator("#detail")).isVisible();
            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#form-heading")).hasText("Edit note");

            button(itemWithTitle(page, title), "Delete").click();

            assertThat(page.locator("#alert")).isVisible();
            assertThat(page.locator("#alert")).containsText(networkFailure
                    ? "Could not reach the server." : "Internal server error");
            assertThat(page.locator("#detail")).isVisible();
            assertThat(page.locator("#detail-title")).hasText(title);
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(api("GET", "/api/notes/" + id, null).statusCode()).isEqualTo(200);
        }
    }

    @ParameterizedTest(name = "failed delete (500) keeps detail and edit form, {0}")
    @MethodSource(MATRIX)
    void failedDeleteWithServerErrorKeepsDetailPanelAndEditForm(BrowserSpec spec) {
        failedDeleteKeepsDetailAndEditForm(spec, false);
    }

    @ParameterizedTest(name = "failed delete (network) shows reachability message, {0}")
    @MethodSource(MATRIX)
    void failedDeleteWithNetworkErrorShowsCouldNotReachTheServer(BrowserSpec spec) {
        failedDeleteKeepsDetailAndEditForm(spec, true);
    }
}