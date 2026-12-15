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
            loading.page.route("**/api/notes", held::set);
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
            failing.page.route("**/api/notes", route -> route.fulfill(new Route.FulfillOptions()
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
            // REQ-007 (AD-04, Gate 2 D-2): the list shows the title only; the description is in View and Edit.
            assertThat(itemWithTitle(page, title)).not().containsText("Body of the note");
            assertThat(page.locator("#empty-state")).isHidden();
            assertThat(page.locator("#title")).hasValue("");
            assertThat(page.locator("#description")).hasValue("");
            assertThat(page.locator("#alert")).isHidden();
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
            assertThat(itemWithTitle(page, newTitle)).not().containsText("new text");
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

    // ---- success messages (REQ-003, REQ-015, REQ-022; AD-03) -------------------------------------------------

    @ParameterizedTest(name = "success messages in the status region, {0}")
    @MethodSource(MATRIX)
    void createUpdateAndDeleteShowASuccessMessageInTheStatusRegionNotTheAlert(BrowserSpec spec) {
        String title = uniqueTitle("status");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.onDialog(dialog -> dialog.accept());
            page.navigate(baseUrl());
            Locator status = page.locator("#status");
            assertThat(status).isHidden();

            fillForm(page, title, "text");
            button(page.locator("#note-form"), "Save").click();
            assertThat(status).isVisible();
            assertThat(status).hasText("Note created.");
            assertThat(page.locator("#alert")).isHidden();

            button(itemWithTitle(page, title), "Edit").click();
            assertThat(status).isHidden();
            fillForm(page, title + "-2", "text 2");
            button(page.locator("#note-form"), "Save").click();
            assertThat(status).hasText("Note updated.");
            assertThat(page.locator("#alert")).isHidden();

            button(itemWithTitle(page, title + "-2"), "Delete").click();
            assertThat(status).hasText("Note deleted.");
            assertThat(page.locator("#alert")).isHidden();
            assertThat(items(page)).hasCount(0);

            fillForm(page, "x", "y");
            button(page.locator("#note-form"), "Cancel").click();
            assertThat(status).isHidden();
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "an error is not announced as success, {0}")
    @MethodSource(MATRIX)
    void aValidationErrorShowsInTheAlertAndNotInTheStatusRegion(BrowserSpec spec) {
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            fillForm(page, "   ", "d");
            button(page.locator("#note-form"), "Save").click();

            assertThat(page.locator("#alert")).isVisible();
            assertThat(page.locator("#status")).isHidden();
            session.assertNoBrowserErrors(400);
        }
    }

    // ---- title-only list (REQ-007, REQ-008, REQ-012; AD-04) --------------------------------------------------

    @ParameterizedTest(name = "list shows titles only, description in view and edit, {0}")
    @MethodSource(MATRIX)
    void listShowsTheTitleOnlyWhileViewAndEditShowTheDescription(BrowserSpec spec) {
        String title = uniqueTitle("titleonly");
        createNote(title, "hidden-in-list-text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            assertThat(itemWithTitle(page, title).locator(".note-title")).hasText(title);
            assertThat(itemWithTitle(page, title)).not().containsText("hidden-in-list-text");
            assertThat(page.locator("#notes .note-description")).hasCount(0);

            button(itemWithTitle(page, title), "View").click();
            assertThat(page.locator("#detail-description")).hasText("hidden-in-list-text");

            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#description")).hasValue("hidden-in-list-text");
            session.assertNoBrowserErrors();
        }
    }

    // ---- REQ-017 / REQ-023 through the UI ---------------------------------------------------------------------

    @ParameterizedTest(name = "saving an edit of a note deleted elsewhere, {0}")
    @MethodSource(MATRIX)
    void savingAnEditOfANoteDeletedElsewhereShowsAnErrorResetsTheFormAndReloads(BrowserSpec spec) {
        String title = uniqueTitle("edit-gone");
        long id = createNote(title, "text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            assertThat(api("DELETE", "/api/notes/" + id, null).statusCode()).isEqualTo(204);

            fillForm(page, title + "-changed", "changed");
            button(page.locator("#note-form"), "Save").click();

            assertThat(page.locator("#alert")).isVisible();
            assertThat(page.locator("#alert")).containsText("Note " + id + " not found");
            assertThat(page.locator("#form-heading")).hasText("New note");
            assertThat(page.locator("#title")).hasValue("");
            assertThat(items(page)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(page.locator("#status")).isHidden();
            session.assertNoBrowserErrors(404);
        }
    }

    @ParameterizedTest(name = "deleting a note already deleted elsewhere, {0}")
    @MethodSource(MATRIX)
    void deletingANoteDeletedElsewhereShowsAnErrorAndReloadsTheList(BrowserSpec spec) {
        String title = uniqueTitle("delete-gone");
        long id = createNote(title, "text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.onDialog(dialog -> dialog.accept());
            page.navigate(baseUrl());
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(api("DELETE", "/api/notes/" + id, null).statusCode()).isEqualTo(204);

            button(itemWithTitle(page, title), "Delete").click();

            assertThat(page.locator("#alert")).isVisible();
            assertThat(page.locator("#alert")).containsText("Note " + id + " not found");
            assertThat(items(page)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(page.locator("#status")).isHidden();
            session.assertNoBrowserErrors(404);
        }
    }

    // ---- REQ-005 server-side idempotency through the UI (AD-02, B-1, N-4) -------------------------------------

    // Simulates a lost response: the request reaches the server and is stored, but the browser never gets the answer.
    private static AtomicBoolean loseTheFirstCreateResponse(Page page, List<String> sentKeys) {
        AtomicBoolean pending = new AtomicBoolean(true);
        page.route("**/api/notes", route -> {
            if ("POST".equals(route.request().method())) {
                sentKeys.add(route.request().headers().get("idempotency-key"));
                if (pending.getAndSet(false)) {
                    route.fetch();
                    route.abort();
                    return;
                }
            }
            route.resume();
        });
        return pending;
    }

    @ParameterizedTest(name = "retry after a lost response creates one note, {0}")
    @MethodSource(MATRIX)
    void retryAfterALostResponseCreatesExactlyOneNote(BrowserSpec spec) {
        String title = uniqueTitle("lost");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> sentKeys = new ArrayList<>();
            loseTheFirstCreateResponse(page, sentKeys);
            page.navigate(baseUrl());
            fillForm(page, title, "once");

            button(page.locator("#note-form"), "Save").click();
            assertThat(page.locator("#alert")).containsText("Could not reach the server.");
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(noteIds()).hasSize(1);

            button(page.locator("#note-form"), "Save").click();

            assertThat(page.locator("#status")).hasText("Note created.");
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(noteIds()).hasSize(1);
            assertThat(sentKeys).hasSize(2);
            assertThat(sentKeys.get(0)).isNotBlank().isEqualTo(sentKeys.get(1));
            assertThat(page.locator("#title")).hasValue("");
        }
    }

    @ParameterizedTest(name = "edit after a lost response gets 409, key dropped, resubmit works, {0}")
    @MethodSource(MATRIX)
    void editedResubmitAfterALostResponseGets409ThenSucceedsWithAFreshKey(BrowserSpec spec) {
        String title = uniqueTitle("conflict");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> sentKeys = new ArrayList<>();
            loseTheFirstCreateResponse(page, sentKeys);
            page.navigate(baseUrl());
            fillForm(page, title, "first text");
            button(page.locator("#note-form"), "Save").click();
            assertThat(page.locator("#alert")).containsText("Could not reach the server.");

            page.locator("#description").fill("edited text");
            button(page.locator("#note-form"), "Save").click();

            assertThat(page.locator("#alert")).isVisible();
            assertThat(page.locator("#alert")).containsText("earlier attempt may already have been saved");
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(page.locator("#description")).hasValue("edited text");
            assertThat(noteIds()).hasSize(1);

            button(page.locator("#note-form"), "Save").click();

            assertThat(page.locator("#status")).hasText("Note created.");
            assertThat(page.locator("#alert")).isHidden();
            assertThat(itemWithTitle(page, title)).hasCount(2);
            assertThat(noteIds()).hasSize(2);
            assertThat(sentKeys).hasSize(3);
            assertThat(sentKeys.get(2)).isNotEqualTo(sentKeys.get(0));
            assertThat(sentKeys.get(1)).isEqualTo(sentKeys.get(0));
            // No assertNoBrowserErrors here: the aborted first response is deliberate and browsers log it.
        }
    }
}