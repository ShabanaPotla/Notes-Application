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
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Behavioural UI evidence in real browsers, run on every entry of the browser matrix (REQ-034, D-13). Each scenario is
 * a separate test whose display name carries its REQ IDs. The scenarios cover REQ-001..REQ-029, REQ-031 and REQ-033
 * (REQ-029 usability is reviewed qualitatively, Q-012). Web-first assertions with an explicit timeout, no sleeps. The
 * application runs on a random port with the in-memory test database, and state is reset through the API.
 *
 * <p>409 recovery (DR-002, C-5): the scenario prints a line "409-SCENARIO real-409" or "409-SCENARIO simulated-409".
 * It uses the real path: a route handler lets the first create POST reach the server ({@code route.fetch()}) and then
 * aborts the response to the page (a lost response); the edited resubmit with the same key gets a real 409 from the
 * server.
 */
@Tag("browser")
class NotesUiBrowserTest extends BrowserTestSupport {

    private static final String MATRIX = "org.example.notes.browser.BrowserMatrix#browsers";
    private static final String SERVER_ERROR_JSON = "{\"status\":500,\"error\":\"Internal Server Error\","
            + "\"message\":\"Internal server error\",\"fieldErrors\":[]}";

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

    // The list buttons are named "<Action> note: <title>" (CR-005), so they are found by that prefix; the form buttons
    // (Save, Cancel) keep their exact visible name.
    private static Locator button(Locator scope, String name) {
        if (List.of("View", "Edit", "Delete").contains(name)) {
            return scope.getByRole(AriaRole.BUTTON,
                    new Locator.GetByRoleOptions().setName(Pattern.compile("^" + name + " note: ")));
        }
        return scope.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(name).setExact(true));
    }

    private static Locator save(Page page) {
        return button(page.locator("#note-form"), "Save");
    }

    // fill() types the text and so honours maxlength; this sets the value as a paste or edited DOM would.
    private static void setValueBypassingMaxlength(Page page, String selector, String value) {
        page.locator(selector).evaluate("(el, v) => { el.value = v; }", value);
    }

    private static void fillForm(Page page, String title, String description) {
        page.locator("#title").fill(title);
        page.locator("#description").fill(description);
    }

    private static void acceptDialogs(Page page, List<String> seen) {
        page.onDialog(dialog -> {
            seen.add(dialog.type() + ":" + dialog.message());
            dialog.accept();
        });
    }

    private static void dismissDialogs(Page page, List<String> seen) {
        page.onDialog(dialog -> {
            seen.add(dialog.type() + ":" + dialog.message());
            dialog.dismiss();
        });
    }

    // ---- REQ-009 empty state --------------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-009 empty state only after a successful empty list, {0}")
    @MethodSource(MATRIX)
    void empty_state_is_shown_only_after_a_successful_empty_list(BrowserSpec spec) {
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
                    .setStatus(500).setContentType("application/json").setBody(SERVER_ERROR_JSON)));
            failing.page.navigate(baseUrl());

            assertThat(failing.page.locator("#alert")).isVisible();
            assertThat(failing.page.locator("#alert")).containsText("Internal server error");
            assertThat(failing.page.locator("#empty-state")).isHidden();
        }
    }

    // ---- REQ-001..REQ-004 create ------------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-001 REQ-002 REQ-003 REQ-004 create a note, see the message and the list entry, {0}")
    @MethodSource(MATRIX)
    void create_a_valid_note_shows_the_success_message_and_the_list_entry(BrowserSpec spec) {
        String title = uniqueTitle("created");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            assertThat(page.locator("#status")).isHidden();

            fillForm(page, title, "Body of the note");
            save(page).click();

            assertThat(page.locator("#status")).hasText("Note created.");
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(page.locator("#empty-state")).isHidden();
            assertThat(page.locator("#title")).hasValue("");
            assertThat(page.locator("#description")).hasValue("");
            assertThat(page.locator("#alert")).isHidden();
            assertThat(api("GET", "/api/notes", null).body()).contains(title);
            session.assertNoBrowserErrors();
        }
    }

    // ---- REQ-006 REQ-007 list ----------------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-006 REQ-007 the list shows titles only, newest first, {0}")
    @MethodSource(MATRIX)
    void list_shows_titles_only_newest_first(BrowserSpec spec) {
        String older = uniqueTitle("older");
        String newer = uniqueTitle("newer");
        createNote(older, "hidden-in-list-older");
        createNote(newer, "hidden-in-list-newer");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            assertThat(items(page)).hasCount(2);
            assertThat(items(page).first().locator(".note-title")).hasText(newer);
            assertThat(items(page).last().locator(".note-title")).hasText(older);
            assertThat(items(page).first()).not().containsText("hidden-in-list");
            assertThat(items(page).last()).not().containsText("hidden-in-list");
            session.assertNoBrowserErrors();
        }
    }

    // ---- REQ-008 view ------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-008 view shows the full note in the details panel, {0}")
    @MethodSource(MATRIX)
    void view_shows_the_details_panel(BrowserSpec spec) {
        String title = uniqueTitle("viewed");
        createNote(title, "Detail text\nsecond line");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            assertThat(page.locator("#detail")).isHidden();

            button(itemWithTitle(page, title), "View").click();

            assertThat(page.locator("#detail")).isVisible();
            assertThat(page.locator("#detail-title")).hasText(title);
            assertThat(page.locator("#detail-description")).containsText("Detail text");
            assertThat(page.locator("#detail-description")).containsText("second line");
            session.assertNoBrowserErrors();
        }
    }

    // ---- REQ-011..REQ-016 edit ---------------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-011 REQ-012 REQ-013 REQ-014 REQ-015 REQ-016 edit pre-fills from a fresh read and updates, {0}")
    @MethodSource(MATRIX)
    void edit_prefills_from_a_fresh_read_and_updates_the_note(BrowserSpec spec) {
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
            assertThat(session.requestCount("GET", "/api/notes/" + id)).isEqualTo(1);

            fillForm(page, newTitle, "new text");
            save(page).click();

            assertThat(page.locator("#status")).hasText("Note updated.");
            assertThat(itemWithTitle(page, newTitle)).hasCount(1);
            assertThat(itemWithTitle(page, newTitle)).not().containsText("new text");
            assertThat(itemWithTitle(page, title)).hasCount(0);
            assertThat(items(page)).hasCount(1);
            assertThat(page.locator("#form-heading")).hasText("New note");
            assertThat(api("GET", "/api/notes/" + id, null).body()).contains(newTitle).contains("new text");
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "REQ-010 REQ-013 a shown details panel shows the new values after an update, {0}")
    @MethodSource(MATRIX)
    void update_refreshes_a_details_panel_that_shows_the_same_note(BrowserSpec spec) {
        String title = uniqueTitle("detail-before");
        String newTitle = uniqueTitle("detail-after");
        createNote(title, "old");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            button(itemWithTitle(page, title), "View").click();
            assertThat(page.locator("#detail-title")).hasText(title);

            button(itemWithTitle(page, title), "Edit").click();
            // Edit pre-fills after a fresh read, so wait for the edit form before typing (no race with the pre-fill).
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            fillForm(page, newTitle, "newer");
            save(page).click();

            assertThat(page.locator("#status")).hasText("Note updated.");
            assertThat(page.locator("#detail")).isVisible();
            assertThat(page.locator("#detail-title")).hasText(newTitle);
            assertThat(page.locator("#detail-description")).hasText("newer");
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "REQ-033 Cancel in edit mode saves nothing, {0}")
    @MethodSource(MATRIX)
    void cancel_in_edit_mode_discards_the_edits(BrowserSpec spec) {
        String title = uniqueTitle("cancel-edit");
        long id = createNote(title, "original");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            fillForm(page, "changed title", "changed text");

            button(page.locator("#note-form"), "Cancel").click();

            assertThat(page.locator("#form-heading")).hasText("New note");
            assertThat(page.locator("#title")).hasValue("");
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(session.requestCount("PUT", "/api/notes/")).isZero();
            assertThat(api("GET", "/api/notes/" + id, null).body()).contains("original");
            session.assertNoBrowserErrors();
        }
    }

    // ---- REQ-024..REQ-028 validation ---------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-024 REQ-025 REQ-026 REQ-027 REQ-028 validation messages per field, values kept, corrected resubmit succeeds, {0}")
    @MethodSource(MATRIX)
    void invalid_input_shows_field_messages_keeps_the_values_and_a_corrected_resubmit_succeeds(BrowserSpec spec) {
        String title = uniqueTitle("corrected");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            Locator alert = page.locator("#alert");

            // Whitespace-only title: the message is next to the title field.
            fillForm(page, "   ", "kept description");
            save(page).click();
            assertThat(page.locator("#title-error")).isVisible();
            assertThat(page.locator("#title-error")).containsText("title must not be blank");
            assertThat(page.locator("#description-error")).isHidden();
            assertThat(alert).isVisible();
            assertThat(page.locator("#title")).hasValue("   ");
            assertThat(page.locator("#description")).hasValue("kept description");
            assertThat(page.locator("#status")).isHidden();

            // Blank description: the message is next to the description field, the title message is gone.
            fillForm(page, "kept title", "");
            save(page).click();
            assertThat(page.locator("#description-error")).containsText("description must not be blank");
            assertThat(page.locator("#title-error")).isHidden();
            assertThat(page.locator("#title")).hasValue("kept title");

            // Both blank: both messages.
            fillForm(page, "", "");
            save(page).click();
            assertThat(page.locator("#title-error")).isVisible();
            assertThat(page.locator("#description-error")).isVisible();

            assertThat(page.locator("#title")).hasAttribute("maxlength", "100");
            assertThat(page.locator("#description")).hasAttribute("maxlength", "1000");

            // Over-length title (101 characters), bypassing maxlength as a paste would.
            String longTitle = "t".repeat(101);
            setValueBypassingMaxlength(page, "#title", longTitle);
            page.locator("#description").fill("d");
            save(page).click();
            assertThat(page.locator("#title-error")).containsText("title must be at most 100 characters");
            assertThat(page.locator("#title")).hasValue(longTitle);

            // Over-length description (1001 characters).
            String longDescription = "d".repeat(1001);
            page.locator("#title").fill("ok");
            setValueBypassingMaxlength(page, "#description", longDescription);
            save(page).click();
            assertThat(page.locator("#description-error")).containsText("description must be at most 1000 characters");
            assertThat(page.locator("#description")).hasValue(longDescription);

            assertThat(save(page)).isEnabled();
            assertThat(items(page)).hasCount(0);
            assertThat(noteIds()).isEmpty();

            // A corrected resubmit succeeds and clears the messages (REQ-028).
            fillForm(page, title, "now valid");
            save(page).click();
            assertThat(page.locator("#status")).hasText("Note created.");
            assertThat(page.locator("#title-error")).isHidden();
            assertThat(page.locator("#description-error")).isHidden();
            assertThat(page.locator("#alert")).isHidden();
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(noteIds()).hasSize(1);
            session.assertNoBrowserErrors(400);
        }
    }

    @ParameterizedTest(name = "REQ-026 REQ-003 an error is shown in the alert and never as a success message, {0}")
    @MethodSource(MATRIX)
    void a_validation_error_shows_in_the_alert_and_not_in_the_status_region(BrowserSpec spec) {
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            fillForm(page, "   ", "d");
            save(page).click();

            assertThat(page.locator("#alert")).isVisible();
            assertThat(page.locator("#status")).isHidden();
            session.assertNoBrowserErrors(400);
        }
    }

    // ---- REQ-005 REQ-028 duplicate-safe create and recovery ----------------------------------------------------

    @ParameterizedTest(name = "REQ-005 double-clicking Save stores exactly one note, {0}")
    @MethodSource(MATRIX)
    void double_clicking_save_creates_exactly_one_note(BrowserSpec spec) {
        String title = uniqueTitle("double");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            fillForm(page, title, "once");

            save(page).dblclick();

            assertThat(itemWithTitle(page, title)).hasCount(1);
            page.waitForLoadState(LoadState.NETWORKIDLE);
            assertThat(session.requestCount("POST", "/api/notes")).isEqualTo(1);
            assertThat(noteIds()).hasSize(1);
            assertThat(items(page)).hasCount(1);
            session.assertNoBrowserErrors();
        }
    }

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

    @ParameterizedTest(name = "REQ-005 REQ-028 retry after a lost response keeps the values and the key and stores one note, {0}")
    @MethodSource(MATRIX)
    void retry_after_a_lost_response_creates_exactly_one_note(BrowserSpec spec) {
        String title = uniqueTitle("lost");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> sentKeys = new ArrayList<>();
            loseTheFirstCreateResponse(page, sentKeys);
            page.navigate(baseUrl());
            fillForm(page, title, "once");

            save(page).click();
            assertThat(page.locator("#alert")).containsText("Could not reach the server.");
            assertThat(page.locator("#status")).isHidden();
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(noteIds()).hasSize(1);

            save(page).click();

            assertThat(page.locator("#status")).hasText("Note created.");
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(noteIds()).hasSize(1);
            assertThat(sentKeys).hasSize(2);
            assertThat(sentKeys.get(0)).isNotBlank().isEqualTo(sentKeys.get(1));
            assertThat(page.locator("#title")).hasValue("");
            // No assertNoBrowserErrors: the aborted first response is deliberate and browsers log it.
        }
    }

    @ParameterizedTest(name = "REQ-005 REQ-028 real 409 recovery: edited resubmit after a lost response keeps the values, then succeeds, {0}")
    @MethodSource(MATRIX)
    void real_409_recovery_after_a_lost_response_keeps_the_edited_values_then_succeeds(BrowserSpec spec) {
        String title = uniqueTitle("conflict");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> sentKeys = new ArrayList<>();
            loseTheFirstCreateResponse(page, sentKeys);
            page.navigate(baseUrl());
            fillForm(page, title, "first text");
            save(page).click();
            assertThat(page.locator("#alert")).containsText("Could not reach the server.");
            assertThat(noteIds()).hasSize(1);

            // Edit the values and save again: same key, different content, so the real server answers 409.
            page.locator("#description").fill("edited text");
            save(page).click();

            assertThat(page.locator("#alert")).isVisible();
            assertThat(page.locator("#alert")).containsText("earlier attempt may already have been saved");
            assertThat(page.locator("#status")).isHidden();
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(page.locator("#description")).hasValue("edited text");
            // The list was refreshed and shows the note stored by the first attempt.
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(noteIds()).hasSize(1);
            System.out.println("409-SCENARIO real-409 browser=" + spec.name()
                    + " (route.fetch() then route.abort(); the second POST got a 409 from the real server)");

            // Save again: a new key was issued after the 409, so this stores the edited note.
            save(page).click();

            assertThat(page.locator("#status")).hasText("Note created.");
            assertThat(page.locator("#alert")).isHidden();
            assertThat(itemWithTitle(page, title)).hasCount(2);
            assertThat(noteIds()).hasSize(2);
            assertThat(api("GET", "/api/notes/" + noteIds().get(0), null).body()).contains("edited text");
            assertThat(sentKeys).hasSize(3);
            assertThat(sentKeys.get(1)).isEqualTo(sentKeys.get(0));
            assertThat(sentKeys.get(2)).isNotEqualTo(sentKeys.get(0));
            // No assertNoBrowserErrors: the aborted first response and the 409 are deliberate and browsers log them.
        }
    }

    @ParameterizedTest(name = "REQ-028 REQ-031 a server error on create keeps the values and the key, a retry succeeds, {0}")
    @MethodSource(MATRIX)
    void server_error_on_create_keeps_the_values_and_the_key(BrowserSpec spec) {
        String title = uniqueTitle("server-error");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> sentKeys = new ArrayList<>();
            AtomicBoolean failNext = new AtomicBoolean(true);
            page.route("**/api/notes", route -> {
                if ("POST".equals(route.request().method())) {
                    sentKeys.add(route.request().headers().get("idempotency-key"));
                    if (failNext.getAndSet(false)) {
                        route.fulfill(new Route.FulfillOptions().setStatus(500).setContentType("application/json")
                                .setBody(SERVER_ERROR_JSON));
                        return;
                    }
                }
                route.resume();
            });
            page.navigate(baseUrl());
            fillForm(page, title, "text");

            save(page).click();

            assertThat(page.locator("#alert")).containsText("Internal server error");
            assertThat(page.locator("#status")).isHidden();
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(page.locator("#description")).hasValue("text");
            assertThat(noteIds()).isEmpty();

            save(page).click();

            assertThat(page.locator("#status")).hasText("Note created.");
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(sentKeys).hasSize(2);
            assertThat(sentKeys.get(1)).isEqualTo(sentKeys.get(0));
            session.assertNoBrowserErrors(500);
        }
    }

    // ---- REQ-018..REQ-023 delete -------------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-018 REQ-019 REQ-021 BR-003 delete asks for confirmation and sends no request when dismissed, {0}")
    @MethodSource(MATRIX)
    void delete_asks_for_confirmation_and_sends_no_request_when_dismissed(BrowserSpec spec) {
        String title = uniqueTitle("keep");
        long id = createNote(title, "stays");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> dialogs = new ArrayList<>();
            dismissDialogs(page, dialogs);
            page.navigate(baseUrl());

            button(itemWithTitle(page, title), "Delete").click();
            page.waitForLoadState(LoadState.NETWORKIDLE);

            assertThat(dialogs).containsExactly("confirm:Delete this note?");
            assertThat(session.requestCount("DELETE", "/api/notes/")).isZero();
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(page.locator("#status")).isHidden();
            assertThat(api("GET", "/api/notes/" + id, null).statusCode()).isEqualTo(200);
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "REQ-019 REQ-020 REQ-022 delete sends one request when accepted, shows the message and the empty state, {0}")
    @MethodSource(MATRIX)
    void delete_sends_exactly_one_request_when_accepted(BrowserSpec spec) {
        String title = uniqueTitle("remove");
        long id = createNote(title, "goes away");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            List<String> dialogs = new ArrayList<>();
            acceptDialogs(page, dialogs);
            page.navigate(baseUrl());

            button(itemWithTitle(page, title), "Delete").click();

            assertThat(page.locator("#status")).hasText("Note deleted.");
            assertThat(itemWithTitle(page, title)).hasCount(0);
            assertThat(dialogs).containsExactly("confirm:Delete this note?");
            assertThat(session.requestCount("DELETE", "/api/notes/" + id)).isEqualTo(1);
            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(api("GET", "/api/notes/" + id, null).statusCode()).isEqualTo(404);
            session.assertNoBrowserErrors(404);
        }
    }

    // ---- REQ-017 REQ-023 not found through the UI --------------------------------------------------------------

    @ParameterizedTest(name = "REQ-017 viewing a note deleted elsewhere gives a not-found message and refreshes the list, {0}")
    @MethodSource(MATRIX)
    void viewing_a_note_deleted_elsewhere_shows_not_found_and_refreshes_the_list(BrowserSpec spec) {
        String title = uniqueTitle("vanishing");
        long id = createNote(title, "x");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            assertThat(itemWithTitle(page, title)).hasCount(1);

            assertThat(api("DELETE", "/api/notes/" + id, null).statusCode()).isEqualTo(204);
            button(itemWithTitle(page, title), "View").click();

            assertThat(page.locator("#alert")).containsText("Note " + id + " not found");
            assertThat(itemWithTitle(page, title)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(page.locator("#detail")).isHidden();
            session.assertNoBrowserErrors(404);
        }
    }

    @ParameterizedTest(name = "REQ-012 REQ-017 clicking Edit on a note deleted elsewhere gives a not-found message and refreshes the list, {0}")
    @MethodSource(MATRIX)
    void clicking_edit_on_a_note_deleted_elsewhere_shows_not_found(BrowserSpec spec) {
        String title = uniqueTitle("edit-click-gone");
        long id = createNote(title, "x");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            assertThat(api("DELETE", "/api/notes/" + id, null).statusCode()).isEqualTo(204);

            button(itemWithTitle(page, title), "Edit").click();

            assertThat(page.locator("#alert")).containsText("Note " + id + " not found");
            assertThat(page.locator("#form-heading")).hasText("New note");
            assertThat(itemWithTitle(page, title)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            session.assertNoBrowserErrors(404);
        }
    }

    @ParameterizedTest(name = "REQ-017 saving an edit of a note deleted elsewhere shows an error, resets the form and reloads, {0}")
    @MethodSource(MATRIX)
    void saving_an_edit_of_a_note_deleted_elsewhere_shows_an_error_and_reloads(BrowserSpec spec) {
        String title = uniqueTitle("edit-gone");
        long id = createNote(title, "text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());
            // The details panel shows the note before it is deleted elsewhere (CR-001).
            button(itemWithTitle(page, title), "View").click();
            assertThat(page.locator("#detail")).isVisible();
            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            assertThat(api("DELETE", "/api/notes/" + id, null).statusCode()).isEqualTo(204);

            fillForm(page, title + "-changed", "changed");
            save(page).click();

            assertThat(page.locator("#alert")).containsText("Note " + id + " not found");
            assertThat(page.locator("#detail")).isHidden();
            assertThat(page.locator("#form-heading")).hasText("New note");
            assertThat(page.locator("#title")).hasValue("");
            assertThat(items(page)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(page.locator("#status")).isHidden();
            session.assertNoBrowserErrors(404);
        }
    }

    // ---- CR-002 Edit pre-fill race ----------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-012 REQ-028 the form is locked while the Edit pre-fill is pending, nothing typed is overwritten, {0}")
    @MethodSource(MATRIX)
    void form_is_locked_while_the_edit_prefill_is_pending(BrowserSpec spec) {
        String title = uniqueTitle("prefill-lock");
        long id = createNote(title, "stored text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            AtomicReference<Route> held = new AtomicReference<>();
            page.route("**/api/notes/" + id, route -> {
                if ("GET".equals(route.request().method()) && held.get() == null) {
                    held.set(route);
                } else {
                    route.resume();
                }
            });
            page.navigate(baseUrl());

            button(itemWithTitle(page, title), "Edit").click();
            page.waitForCondition(() -> held.get() != null);

            assertThat(page.locator("#title")).isDisabled();
            assertThat(page.locator("#description")).isDisabled();
            assertThat(save(page)).isDisabled();
            assertThat(page.locator("#form-heading")).hasText("New note");

            held.get().resume();

            assertThat(page.locator("#form-heading")).hasText("Edit note");
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(page.locator("#description")).hasValue("stored text");
            assertThat(page.locator("#title")).isEnabled();
            assertThat(save(page)).isEnabled();
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "REQ-012 an out-of-order Edit response is ignored, the latest Edit click wins, {0}")
    @MethodSource(MATRIX)
    void out_of_order_edit_prefill_response_is_ignored(BrowserSpec spec) {
        String first = uniqueTitle("edit-first");
        String second = uniqueTitle("edit-second");
        long firstId = createNote(first, "first text");
        createNote(second, "second text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            AtomicReference<Route> held = new AtomicReference<>();
            page.route("**/api/notes/" + firstId, route -> {
                if ("GET".equals(route.request().method()) && held.get() == null) {
                    held.set(route);
                } else {
                    route.resume();
                }
            });
            page.navigate(baseUrl());

            button(itemWithTitle(page, first), "Edit").click();
            page.waitForCondition(() -> held.get() != null);
            button(itemWithTitle(page, second), "Edit").click();
            assertThat(page.locator("#title")).hasValue(second);
            assertThat(page.locator("#title")).isEnabled();

            // The stale answer for the first note arrives last and must not replace the form.
            held.get().resume();
            page.waitForLoadState(LoadState.NETWORKIDLE);

            assertThat(page.locator("#form-heading")).hasText("Edit note");
            assertThat(page.locator("#title")).hasValue(second);
            assertThat(page.locator("#description")).hasValue("second text");
            session.assertNoBrowserErrors();
        }
    }

    // ---- CR-005 accessible names -------------------------------------------------------------------------------

    @ParameterizedTest(name = "REQ-029 the list buttons have accessible names that include the note title, {0}")
    @MethodSource(MATRIX)
    void list_buttons_have_accessible_names_that_include_the_title(BrowserSpec spec) {
        String title = uniqueTitle("a11y");
        createNote(title, "x");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            page.navigate(baseUrl());

            for (String action : List.of("View", "Edit", "Delete")) {
                Locator named = itemWithTitle(page, title).getByRole(AriaRole.BUTTON,
                        new Locator.GetByRoleOptions().setName(action + " note: " + title).setExact(true));
                assertThat(named).hasCount(1);
                assertThat(named).hasText(action);
            }
            session.assertNoBrowserErrors();
        }
    }

    @ParameterizedTest(name = "REQ-023 deleting a note already deleted elsewhere shows an error and reloads the list, {0}")
    @MethodSource(MATRIX)
    void deleting_a_note_deleted_elsewhere_shows_an_error_and_reloads_the_list(BrowserSpec spec) {
        String title = uniqueTitle("delete-gone");
        long id = createNote(title, "text");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            acceptDialogs(page, new ArrayList<>());
            page.navigate(baseUrl());
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(api("DELETE", "/api/notes/" + id, null).statusCode()).isEqualTo(204);

            button(itemWithTitle(page, title), "Delete").click();

            assertThat(page.locator("#alert")).containsText("Note " + id + " not found");
            assertThat(items(page)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            assertThat(page.locator("#status")).isHidden();
            session.assertNoBrowserErrors(404);
        }
    }

    // ---- REQ-031 robustness ------------------------------------------------------------------------------------

    private void failedDeleteKeepsDetailAndEditForm(BrowserSpec spec, boolean networkFailure) {
        String title = uniqueTitle("survivor");
        long id = createNote(title, "still here");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            acceptDialogs(page, new ArrayList<>());
            page.route("**/api/notes/" + id, route -> {
                if (!"DELETE".equals(route.request().method())) {
                    route.resume();
                } else if (networkFailure) {
                    route.abort();
                } else {
                    route.fulfill(new Route.FulfillOptions().setStatus(500).setContentType("application/json")
                            .setBody(SERVER_ERROR_JSON));
                }
            });
            page.navigate(baseUrl());
            button(itemWithTitle(page, title), "View").click();
            assertThat(page.locator("#detail")).isVisible();
            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#form-heading")).hasText("Edit note");

            button(itemWithTitle(page, title), "Delete").click();

            assertThat(page.locator("#alert")).containsText(networkFailure
                    ? "Could not reach the server." : "Internal server error");
            assertThat(page.locator("#status")).isHidden();
            assertThat(page.locator("#detail")).isVisible();
            assertThat(page.locator("#detail-title")).hasText(title);
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            assertThat(page.locator("#title")).hasValue(title);
            assertThat(itemWithTitle(page, title)).hasCount(1);
            assertThat(api("GET", "/api/notes/" + id, null).statusCode()).isEqualTo(200);
        }
    }

    @ParameterizedTest(name = "REQ-031 REQ-028 a failed delete (500) keeps the details panel and the edit form, {0}")
    @MethodSource(MATRIX)
    void failed_delete_with_server_error_keeps_detail_panel_and_edit_form(BrowserSpec spec) {
        failedDeleteKeepsDetailAndEditForm(spec, false);
    }

    @ParameterizedTest(name = "REQ-031 a failed delete (network) shows the reachability message, {0}")
    @MethodSource(MATRIX)
    void failed_delete_with_network_error_shows_could_not_reach_the_server(BrowserSpec spec) {
        failedDeleteKeepsDetailAndEditForm(spec, true);
    }

    @ParameterizedTest(name = "REQ-031 text that looks like HTML is displayed as text, {0}")
    @MethodSource(MATRIX)
    void html_looking_title_is_displayed_as_text(BrowserSpec spec) {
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

    @ParameterizedTest(name = "REQ-031 REQ-003 REQ-015 REQ-022 success messages use the status region, never the alert, {0}")
    @MethodSource(MATRIX)
    void create_update_and_delete_show_a_success_message_in_the_status_region(BrowserSpec spec) {
        String title = uniqueTitle("status");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            acceptDialogs(page, new ArrayList<>());
            page.navigate(baseUrl());
            Locator status = page.locator("#status");
            assertThat(status).isHidden();

            fillForm(page, title, "text");
            save(page).click();
            assertThat(status).hasText("Note created.");
            assertThat(page.locator("#alert")).isHidden();

            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            assertThat(status).isHidden();
            fillForm(page, title + "-2", "text 2");
            save(page).click();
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

    @ParameterizedTest(name = "REQ-031 REQ-034 the full happy path produces no console error, page error or failed request, {0}")
    @MethodSource(MATRIX)
    void happy_path_produces_no_console_error_page_error_or_failed_request(BrowserSpec spec) {
        String title = uniqueTitle("clean");
        try (BrowserSession session = session(spec)) {
            Page page = session.page;
            acceptDialogs(page, new ArrayList<>());
            page.navigate(baseUrl());
            assertThat(page.locator("#empty-state")).isVisible();

            fillForm(page, title, "text");
            save(page).click();
            assertThat(itemWithTitle(page, title)).hasCount(1);

            button(itemWithTitle(page, title), "View").click();
            assertThat(page.locator("#detail-title")).hasText(title);

            button(itemWithTitle(page, title), "Edit").click();
            assertThat(page.locator("#form-heading")).hasText("Edit note");
            fillForm(page, title + "-2", "text 2");
            save(page).click();
            assertThat(itemWithTitle(page, title + "-2")).hasCount(1);

            button(itemWithTitle(page, title + "-2"), "Delete").click();
            assertThat(items(page)).hasCount(0);
            assertThat(page.locator("#empty-state")).isVisible();
            page.waitForLoadState(LoadState.NETWORKIDLE);

            // A Content-Security-Policy violation (inline script, external resource) would be a console error.
            session.assertNoBrowserErrors();
        }
    }
}
