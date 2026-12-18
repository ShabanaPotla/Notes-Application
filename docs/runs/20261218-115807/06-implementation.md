---
run_id: "20261218-115807"
stage: implementation
agent: developer
status: completed
inputs:
  - docs/runs/20261218-115807/01-requirements.md (approved)
  - docs/runs/20261218-115807/03-architecture.md (approved, Gate 2)
  - docs/runs/20261218-115807/04-design-review.md (conditions C-1..C-7)
  - docs/runs/20261218-115807/05-plan.md (approved, Gate 2)
iteration: 1
created: "2026-12-18"
---

# Implementation Report

## 1. Summary

TASK-001..TASK-012 were executed in plan order against the approved Gate 2 file list. The Notes application was rebuilt in place: 47 files overwritten, 3 deleted (`ClockConfig.java`, `web/JsonConfig.java`, `web/StrictJsonTest.java`), 1 added (`model/NoteSummary.java`), `favicon.svg` untouched. `pom.xml`, the Java release, dependencies, plugins and `data/` are unchanged. No git write operation was run, and the app was never started on `./data/notes-v2` (C-4).

Final results (actual runs, section 6): non-browser suite 253 tests, 0 failures, 0 errors, 0 skipped, exit 0. Browser suite 100 tests, 0 failures, 0 errors, 0 skipped, exit 0. All four browser entries ran (Chromium, Firefox, installed Edge, installed Chrome). The 409 browser scenario ran the real path.

## 2. Completed Tasks

| Task ID | Status | Requirement IDs |
|---|---|---|
| TASK-001 | completed | REQ-032, REQ-033 |
| TASK-002 | completed | REQ-002, REQ-007, REQ-008, REQ-024, REQ-025, REQ-026, REQ-032 |
| TASK-003 | completed | REQ-002, REQ-005, REQ-006, REQ-007, REQ-014, REQ-020, REQ-027 |
| TASK-004 | completed | REQ-002, REQ-005, REQ-006, REQ-008, REQ-014, REQ-017, REQ-020, REQ-023 |
| TASK-005 | completed | REQ-001..REQ-008, REQ-013, REQ-014, REQ-017, REQ-020, REQ-023..REQ-028, REQ-031 |
| TASK-006 | completed | CON-001 (hardening), REQ-002, REQ-031 |
| TASK-007 | completed | REQ-001..REQ-028, REQ-031, REQ-032, REQ-033 |
| TASK-008 | completed | REQ-030 |
| TASK-009 | completed | REQ-001, REQ-003..REQ-012, REQ-015, REQ-016, REQ-018..REQ-022, REQ-026, REQ-028, REQ-029, REQ-033, REQ-034 |
| TASK-010 | completed | REQ-034, REQ-031 |
| TASK-011 | completed | REQ-001..REQ-029, REQ-031, REQ-033, REQ-034 |
| TASK-012 | completed | REQ-030, REQ-031, REQ-032, REQ-034 |

## 3. Files Created

- `src/main/java/org/example/notes/model/NoteSummary.java` (TASK-002)

## 4. Files Modified

Paths below are under `src/main/java/org/example/notes/` (M), `src/main/resources/` (R), `src/test/java/org/example/notes/` (T), `src/test/resources/` (TR). All are overwrites.

| Task | Files |
|---|---|
| TASK-002 | M/NotesApplication, M/model/Note, M/validation/NonBlankText, M/validation/NonBlankTextValidator, M/web/NoteRequest, T/web/NoteRequestValidationTest |
| TASK-003 | M/persistence/NoteRepository, M/persistence/IdempotentInsert, M/persistence/JdbcNoteRepository, R/schema.sql (comments only), TR/application.properties (comment only), T/persistence/JdbcNoteRepositoryTest; **deleted** M/ClockConfig.java |
| TASK-004 | M/service/NoteService, CreateResult, NoteNotFoundException, IdempotencyConflictException, T/service/NoteServiceTest, T/service/FakeNoteRepository |
| TASK-005 | M/web/NoteController, InvalidIdempotencyKeyException, ApiError, GlobalExceptionHandler, T/web/NoteControllerTest, GlobalExceptionHandlerTest, LocalMockMvcConfig; **deleted** M/web/JsonConfig.java, T/web/StrictJsonTest.java |
| TASK-006 | M/web/LocalRequestFilter (Javadoc only), R/application.properties (one comment line only), T/web/LocalRequestFilterTest, FilterRandomPortTest |
| TASK-007 | T/NotesApiIntegrationTest, PersistenceRestartTest, ContextLoadsTest, TestIsolationTest, PackageStructureTest |
| TASK-008 | T/PerformanceTest |
| TASK-009 | R/static/index.html, app.js, style.css, T/StaticUiGuardTest (favicon.svg unchanged) |
| TASK-010 | T/browser/BrowserTestSupport, BrowserSession, BrowserSpec, BrowserMatrix, BrowserReport, BrowserLaunchTest, BrowserLaunchPolicyTest |
| TASK-011 | T/browser/NotesUiBrowserTest |

Verified at TASK-012: `git status --porcelain src` shows 51 entries = 3 `D` + 47 `M` + 1 `??` (NoteSummary). `git diff --name-status` shows no `R`. `git status --porcelain pom.xml data` is empty. HEAD is still `b254568af46af1e7fd131435be57d71a718e40a4`.

## 5. Implementation Details

- **TASK-001**: `git rev-parse HEAD` = `b254568af46af1e7fd131435be57d71a718e40a4`. `git status --porcelain src pom.xml` printed nothing. C-4 acknowledged: no stage run of the app on `./data/notes-v2`, no access to `data/notes-v2.mv.db`.
- **TASK-002**: `NoteSummary(long id, String title)` record. Validator treats whitespace, space separators, Cf and Cc code points as blank (D-16 option a); Javadoc carries the C-6 limitation note (letters, marks, symbols, surrogates, unassigned count as content); documenting passing case U+FE0F alone.
- **TASK-003**: port has only `insertIdempotent`, `findAllSummaries`, `findById`, `update`, `delete`. Keyed insert in one `TransactionTemplate`, duplicate key then re-read, one retry. `created_at` = `LocalDateTime.now(ZoneOffset.UTC)`. `schema.sql` diff is comment lines only; both DDL statements unchanged. No remaining reference to `Clock` before `ClockConfig` was removed.
- **TASK-004**: `NoteService.create(key, title, description)`; fingerprint = SHA-256 over version byte 0x01, then per field a 4-byte length and 2-byte big-endian code units (D-17). Messages carry ids only.
- **TASK-005**: `create` declares `@Valid @RequestBody` first and `@RequestHeader(required = false)` second; the key check is the first statement; no class-level validation annotation and no constraint annotation on parameters (C-7; guarded by a reflection test and `grep` of `src/main` found no `Validated`). Handler: no 415 override (D-9), no integrity-to-400 mapping (D-15), D-18 logging (database failures logged by class names, SQL state and vendor code only; client errors not logged).
- **TASK-006**: filter logic unchanged (content matches existing code, C-2), Javadoc re-traced to CON-001. `application.properties`: all property keys and values unchanged (diff shows one comment line), no `logging.level`.
- **TASK-007**: full-stack tests on random port and in-memory H2; REQ-005 double submit (concurrent, bounded waits), retry, 409 recovery (K+A 201, K+B 409, new key + B 201, both listed), missing key with valid body gives 400 and unchanged count. `PersistenceRestartTest` includes a pre-created database with the existing DDL and rows in a `@TempDir` and an R-12 case (old fingerprint gives 409).
- **TASK-008**: seeding through the repository, 20 warm-up and 20 measured iterations per operation, asserts max below 2000 ms, prints min/median/max.
- **TASK-009**: rebuilt UI (per-field message slots, fresh `GET` on Edit, one key per create submission, keys kept on 400/5xx/network failure, new key plus list refresh on 409, values kept on every failure, details panel refreshed after an update of the shown note). `StaticUiGuardTest` extended.
- **TASK-010**: `BrowserSpec.evidence()` and report lines state what each entry counts for; Chromium is `CHROMIUM_ENGINE_ONLY`. `BrowserLaunchPolicyTest` has no browser. Assertion timeout set to 10 s explicitly.
- **TASK-011**: 24 scenario methods, each run on 4 browsers (96 executions); display names carry REQ IDs. 409 scenario prints `409-SCENARIO real-409 browser=<name>`.

## 6. Tests Executed

All commands run from the project root. Exit code 0 unless stated.

| Command | Result | Evidence |
|---|---|---|
| `mvn test -DexcludedGroups=browser -Dtest=NoteRequestValidationTest -Dsurefire.failIfNoSpecifiedTests=false` (TASK-002) | exit 0 | 58 run, 0 failures, 0 errors, 0 skipped |
| `... -Dtest=JdbcNoteRepositoryTest ...` (TASK-003) | exit 0 | 25 run, 0/0/0 |
| `... -Dtest=NoteServiceTest ...` (TASK-004) | exit 0 | 23 run, 0/0/0 |
| `... -Dtest=NoteControllerTest,GlobalExceptionHandlerTest ...` (TASK-005) | exit 0 | 49 run (27 + 22), 0/0/0 |
| `... -Dtest=LocalRequestFilterTest,FilterRandomPortTest ...` (TASK-006) | exit 0 | 30 run (28 + 2), 0/0/0 |
| `... -Dtest=NotesApiIntegrationTest,PersistenceRestartTest,ContextLoadsTest,TestIsolationTest,PackageStructureTest ...` (TASK-007), first run | **exit 1** | 45 run, 1 failure: `TestIsolationTest.testPropertiesFileUsesAnInMemoryUrl` (my test also matched the word "./data" in a comment line of the properties file) |
| `... -Dtest=TestIsolationTest ...` after fixing the test to ignore comment lines | exit 0 | 3 run, 0/0/0. Other classes of the first run: ContextLoadsTest 3, NotesApiIntegrationTest 26, PackageStructureTest 7, PersistenceRestartTest 6, all 0 failures |
| `... -Dtest=PerformanceTest ...` (TASK-008) | exit 0 | 1 run, 0/0/0. create min/med/max 5/6/8 ms, list(1040) 5/6/7, view 3/4/6, update 4/5/7, delete 2/3/5 |
| `... -Dtest=StaticUiGuardTest ...` (TASK-009) | exit 0 | 16 run, 0/0/0 |
| `... -Dtest=BrowserLaunchPolicyTest ...` (TASK-010) | exit 0 | 6 run, 0/0/0 |
| `mvn test -Dgroups=browser -Dtest=BrowserLaunchTest -Dsurefire.failIfNoSpecifiedTests=false` (TASK-010) | exit 0 | 4 run, 0/0/0 |
| `mvn test -Dgroups=browser -Dtest=NotesUiBrowserTest -Dsurefire.failIfNoSpecifiedTests=false` (TASK-011), first run | **exit 1** | 96 run, 6 failures, 3 errors, all on chromium, msedge and chrome (index [1],[3],[4]): `update_refreshes_a_details_panel_that_shows_the_same_note`, `happy_path_produces_no_console_error_page_error_or_failed_request`, `create_update_and_delete_show_a_success_message_in_the_status_region`. Cause: test typed into the form before the fresh-read pre-fill of Edit finished, so the pre-fill overwrote the typed text (test race, not an app defect) |
| same command after the test waits for the heading "Edit note" before typing (3 tests, plus the cancel-edit test for robustness) | exit 0 | 96 run, 0 failures, 0 errors, 0 skipped |
| `mvn test -DexcludedGroups=browser` (TASK-012, step 1) | exit 0, BUILD SUCCESS | **253 run, 0 failures, 0 errors, 0 skipped**. Per class: BrowserLaunchPolicyTest 6, ContextLoadsTest 3, NotesApiIntegrationTest 26, PackageStructureTest 7, PerformanceTest 1, JdbcNoteRepositoryTest 25, PersistenceRestartTest 6, NoteServiceTest 23, StaticUiGuardTest 16, TestIsolationTest 3, FilterRandomPortTest 2, GlobalExceptionHandlerTest 22, LocalRequestFilterTest 28, NoteControllerTest 27, NoteRequestValidationTest 58. Performance max (ms): create 5, list 8, view 4, update 4, delete 3 (all far below 2000) |
| `mvn test -Dgroups=browser` (TASK-012, step 2) | exit 0, BUILD SUCCESS | **100 run, 0 failures, 0 errors, 0 skipped** (BrowserLaunchTest 4, NotesUiBrowserTest 96) |

Browser report lines (copied): `ran name=chromium required=true evidence=CHROMIUM_ENGINE_ONLY version=159.0.8154.6`; `ran name=firefox ... version=159.0`; `ran name=msedge required=false evidence=EDGE version=159.0.4402.55`; `ran name=chrome required=false evidence=CHROME version=159.0.8154.107`; Playwright 1.65.1. Chrome and Edge are reported as run because their own installed channels launched; Chromium is additional evidence only. No browser download was needed or attempted.

**C-5**: the 409 scenario ran the **real 409** path on all four browsers (`route.fetch()` then `route.abort()`, second POST received a 409 from the real server). The simulated fallback was not used.

Skipped checks: none skipped. Not run by design: `mvn spring-boot:run`, `java -jar`, `mvn test` as a single combined run.

## 7. Requirement Traceability

| REQ | Task | Main files | Tests |
|---|---|---|---|
| REQ-001, REQ-002 | 003, 004, 005, 009 | NoteController, NoteService, JdbcNoteRepository, app.js | NoteControllerTest, JdbcNoteRepositoryTest, NotesApiIntegrationTest, PersistenceRestartTest, NotesUiBrowserTest |
| REQ-003, REQ-004 | 009 | app.js, index.html | NotesUiBrowserTest, StaticUiGuardTest |
| REQ-005 | 003, 004, 005, 009 | JdbcNoteRepository, NoteService (fingerprint), NoteController, app.js | JdbcNoteRepositoryTest (concurrent), NoteServiceTest, NoteControllerTest, NotesApiIntegrationTest, PersistenceRestartTest, NotesUiBrowserTest (double click, lost response, real 409) |
| REQ-006, REQ-007 | 002, 003, 005, 009 | NoteSummary, JdbcNoteRepository, NoteController, app.js | JdbcNoteRepositoryTest, NoteControllerTest, StaticUiGuardTest, NotesUiBrowserTest |
| REQ-008, REQ-012 | 005, 009 | NoteController, app.js | NoteControllerTest, NotesUiBrowserTest |
| REQ-009 | 009 | app.js, index.html | NotesUiBrowserTest |
| REQ-010..REQ-016 | 004, 005, 009 | NoteService, NoteController, app.js | NoteServiceTest, NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-017, REQ-023 | 004, 005, 009 | NoteService, GlobalExceptionHandler, app.js | NoteServiceTest, GlobalExceptionHandlerTest, NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-018..REQ-022 | 003, 009 | JdbcNoteRepository, app.js | JdbcNoteRepositoryTest, NotesUiBrowserTest |
| REQ-024..REQ-027 | 002, 005 | NonBlankText(Validator), NoteRequest, NoteController, GlobalExceptionHandler | NoteRequestValidationTest, NoteControllerTest (check-order rows a..f), NotesApiIntegrationTest, JdbcNoteRepositoryTest (backstop) |
| REQ-026, REQ-028 | 005, 009 | ApiError, app.js | GlobalExceptionHandlerTest, NotesUiBrowserTest, StaticUiGuardTest |
| REQ-029 | 009 | UI files | StaticUiGuardTest, NotesUiBrowserTest (support only; qualitative review pending, Q-012) |
| REQ-030 | 008 | none | PerformanceTest |
| REQ-031 | 005, 006, 010 | GlobalExceptionHandler, LocalRequestFilter | GlobalExceptionHandlerTest (log sentinel tests), NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-032 | 002, 007 | package layout | PackageStructureTest (support; qualitative review pending, Q-012) |
| REQ-033 | 007, 009 | NoteController, JdbcNoteRepository, app.js | NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-034 | 009, 010, 011 | UI files, browser support | BrowserLaunchTest, BrowserLaunchPolicyTest, NotesUiBrowserTest |
| CON-001, CON-004 (hardening) | 006, 007 | LocalRequestFilter, application.properties | LocalRequestFilterTest, FilterRandomPortTest, ContextLoadsTest, TestIsolationTest |

## 8. Known Issues

- No failing test remains. Two intermediate failures were fixed within scope (section 6): a test bug in `TestIsolationTest`, and a test race in 3 browser tests (typing before the Edit pre-fill finished).
- REQ-029 and REQ-032 are not machine-verified; they await code review (Q-012).
- Gate 2 behaviour changes in effect: `{"title":123}` is accepted as text "123" (D-8; documented by a test); 415 for a wrong content type (D-9); invisible-only text rejected (D-16); a retried create with an old-app key gets 409 (D-17, R-12, documented by a test).
- Line endings: Git warns that LF will be replaced by CRLF on the rewritten files (existing autocrlf setting). No whitespace diff was inspected.
- Chrome and Edge evidence is from the installed channels present on this machine (versions above); other machines may skip them.
- The real file `data/notes-v2.mv.db` was never opened; compatibility with it is shown only through a pre-created temp database with the existing DDL, not the real file.

## 9. Remaining Tasks

None. TASK-001..TASK-012 are done. Next: code review (create check order C-7, REQ-029/REQ-032 qualitative review, deviations below).

### Deviations from the plan (for the reviewer)

1. **Order of test execution**: the old tests of TASK-006, 007 and 008 did not compile after the TASK-003..005 port change (R-P1). Their rewritten versions (all in the Gate 2 list) were therefore written before the per-task test runs of TASK-003..005; those tests were run once the module compiled. Results are recorded per task above.
2. `PackageStructureTest` guard "web has no direct database access" now allows exactly one import, `java.sql.SQLException`, because `GlobalExceptionHandler` reads the SQL state and vendor code for the D-18 sanitised log line. All other `java.sql`, `javax.sql`, JDBC and Spring-JDBC imports in `web` are still forbidden.
3. `TestIsolationTest` no longer reads the timestamp of `data/notes-v2.mv.db` (the old test did). To honour C-4 (no access to that file) the guard now asserts only the in-memory URL (configured, actual connection and test properties file).
4. Added a documenting test for D-8 (JSON number accepted as text) and for R-12; neither is a new requirement.
5. `application.properties` (main and test) and `schema.sql` changed by comment lines only; `LocalRequestFilter` by Javadoc only.

## 10. Handoff

- run_id: 20261218-115807
- completed_stage: implementation
- Status: completed
- input_artifacts: 01-requirements.md, 03-architecture.md, 04-design-review.md, 05-plan.md, existing `src/**` and `pom.xml`
- output_artifact: docs/runs/20261218-115807/06-implementation.md
- important_findings: all 12 tasks done; 253 non-browser and 100 browser tests pass; 409 scenario ran the real path; no pom, dependency or data change; deviations listed in section 9
- unresolved_questions: none
- approval_required: none
- Next agent: code-reviewer

## 11. Rework after code review iteration 1

Scope: CR-001..CR-005 (Low) from `07-code-review.md`. Only files already in the Gate 2 file list were edited. No new, renamed or deleted file. `pom.xml`, the Java release and dependencies are unchanged. The app was never started, `./data/notes-v2` and `data/notes-v2.mv.db` were not touched (C-4), and no git write operation ran. C-7 is intact (`NoteController` was not edited).

### Per-finding change

| CR | Change | Files | Tests |
|---|---|---|---|
| CR-001 | In `save`, the update-404 branch now hides the details panel when it shows the deleted note (`detailShows(updatingId)`), before `resetForm()` and the list reload (architecture section 10, "Hide details"). | `static/app.js` | `NotesUiBrowserTest.saving_an_edit_of_a_note_deleted_elsewhere_shows_an_error_and_reloads` now opens View first and asserts `#detail` is hidden |
| CR-002 | `startEdit` takes a request token (`const token = ++editSeq`) and locks the title, description and Save while the fresh read is pending (`setLoadingEdit`). A response whose token is no longer current is ignored. `resetForm` also bumps the token and unlocks, so Cancel or a successful save invalidates a pending pre-fill. Edit is ignored while a save is in flight, and `save` returns early while the pre-fill loads. Result: text cannot be typed during the load, so it cannot be overwritten, and out-of-order responses cannot replace the form. | `static/app.js` | New browser tests `form_is_locked_while_the_edit_prefill_is_pending` (GET held by a route; asserts disabled fields and Save, then values and enabled state after release) and `out_of_order_edit_prefill_response_is_ignored` (first Edit held, second Edit click wins, then the stale response is released and must not change the form). New guard `StaticUiGuardTest.editPrefillGuardsAgainstStaleResponses` |
| CR-003 | All 46 non-ASCII characters in the test source (invisible characters, NBSP, ideographic space, emoji) are now `\uXXXX` escapes (emoji as surrogate pairs). Values are unchanged. No non-ASCII character remains in the file. | `web/NoteRequestValidationTest.java` | Same 58 tests, all pass |
| CR-004 | `handleExceptionInternal` now logs when the status is 5xx, through a new `logFrameworkFailure(ex)`. It logs the exception class and the root-cause class only: no message, no body, no stack trace (D-18). Client errors stay unlogged. Class Javadoc updated. | `web/GlobalExceptionHandler.java` | New `GlobalExceptionHandlerTest.frameworkMapped5xxIsLoggedByClassNameOnly`: an unserialisable list element gives a Spring-mapped 500; asserts `HttpMessageNotWritableException` is logged and neither the sentinel nor "No serializer found" is. Mutation check: with the new call removed, this test failed (1 failure); the call was restored |
| CR-005 | `button(...)` takes an optional `ariaLabel`, set with `setAttribute("aria-label", ...)` (text, not HTML). The list buttons use "View note: <title>", "Edit note: <title>" and "Delete note: <title>". The visible text is unchanged. | `static/app.js` | New browser test `list_buttons_have_accessible_names_that_include_the_title`; new guard `StaticUiGuardTest.listButtonsHaveAccessibleNamesWithTheTitle`. The `button(...)` helper in `NotesUiBrowserTest` now finds View/Edit/Delete by the `^<Action> note: ` prefix, because the exact names changed |

Files changed in this rework: `src/main/resources/static/app.js`, `src/main/java/org/example/notes/web/GlobalExceptionHandler.java`, `src/test/java/org/example/notes/web/NoteRequestValidationTest.java`, `src/test/java/org/example/notes/web/GlobalExceptionHandlerTest.java`, `src/test/java/org/example/notes/StaticUiGuardTest.java`, `src/test/java/org/example/notes/browser/NotesUiBrowserTest.java`.

### Tests executed in the rework (actual results)

| Command | Exit | Result |
|---|---|---|
| `mvn -q -B test -DexcludedGroups=browser -Dtest=GlobalExceptionHandlerTest,NoteRequestValidationTest -Dsurefire.failIfNoSpecifiedTests=false` | 0 | GlobalExceptionHandlerTest 23 run, NoteRequestValidationTest 58 run, 0 failures, 0 errors, 0 skipped (from the reports of that run). The logged stack traces in the output come from existing tests of unexpected exceptions |
| mutation check: same class with the `logFrameworkFailure` call removed | non-zero | `GlobalExceptionHandlerTest` 23 run, 1 failure (`frameworkMapped5xxIsLoggedByClassNameOnly`); code restored |
| `mvn -B test -DexcludedGroups=browser -Dtest=StaticUiGuardTest -Dsurefire.failIfNoSpecifiedTests=false` | 0 | 18 run, 0 failures, 0 errors, 0 skipped |
| `mvn -B test -Dgroups=browser -Dtest=NotesUiBrowserTest -Dsurefire.failIfNoSpecifiedTests=false` | 0 | 108 run (27 scenarios x 4 browsers), 0 failures, 0 errors, 0 skipped |
| `mvn -B clean test -DexcludedGroups=browser` | 0, BUILD SUCCESS | **256 run, 0 failures, 0 errors, 0 skipped** (BrowserLaunchPolicyTest 6, ContextLoadsTest 3, NotesApiIntegrationTest 26, PackageStructureTest 7, PerformanceTest 1, JdbcNoteRepositoryTest 25, PersistenceRestartTest 6, NoteServiceTest 23, StaticUiGuardTest 18, TestIsolationTest 3, FilterRandomPortTest 2, GlobalExceptionHandlerTest 23, LocalRequestFilterTest 28, NoteControllerTest 27, NoteRequestValidationTest 58). `clean` removed the stale reports (CR-008); counts are from this run only |
| `mvn -B test -Dgroups=browser` | 0, BUILD SUCCESS | **112 run, 0 failures, 0 errors, 0 skipped** (BrowserLaunchTest 4, NotesUiBrowserTest 108). Browsers ran: chromium (CHROMIUM_ENGINE_ONLY), firefox, msedge, chrome. `409-SCENARIO real-409` printed for all four |

`git status --porcelain pom.xml data` is empty after the runs. Counts changed from 253 to 256 non-browser (+1 handler test, +2 guards) and from 100 to 112 browser (+3 scenarios x 4 browsers).

### Known limitations of the rework

- The stale-response browser test releases the held response and then waits for network idle before asserting. It proves the final form state, not the exact moment the stale response is processed.
- While the pre-fill is pending the form is locked, so a draft typed into the create form before clicking Edit is replaced by the stored values (the same as before, now without a typing race).
- Verification must still re-run both suites, because this rework changed the counts.
