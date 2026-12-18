---
run_id: "20261218-115807"
stage: code-review
agent: code-reviewer
status: approved
inputs:
  - docs/runs/20261218-115807/01-requirements.md (approved, Gate 1)
  - docs/runs/20261218-115807/03-architecture.md (approved, iteration 2, Gate 2)
  - docs/runs/20261218-115807/04-design-review.md (approved, iteration 2, conditions C-1..C-7)
  - docs/runs/20261218-115807/05-plan.md (approved, Gate 2)
  - docs/runs/20261218-115807/06-implementation.md (completed)
  - "git diff / git status --porcelain of src/ against b254568af46af1e7fd131435be57d71a718e40a4 (uncommitted working tree)"
  - pom.xml (read only; unchanged)
  - "06-implementation.md section 11 (rework of CR-001..CR-005) and the working-tree changes to the six rework files"
iteration: 2
created: "2026-12-18"
updated: "2026-12-18"
---

# Code Review

> Iteration 2 is recorded in section 10. Sections 1-9 are the unchanged iteration-1 record; the current status of every finding is in section 10.3.

## 1. Review Summary

- Result: **approved** (iteration 1 of 3). There are no Critical, High or Medium findings. The five Low findings are recommended corrections. None of them blocks verification.
- I reviewed the actual uncommitted diff against base commit `b254568af46af1e7fd131435be57d71a718e40a4`. HEAD is still that commit. I read every main source and resource file in full, plus the web, service, persistence, integration, guard, restart and performance tests. For the browser tests I read the 409, lost-response, edit and 404 scenarios and the timeout setup.
- Upstream check: `01-requirements.md`, `03-architecture.md` and `05-plan.md` are `approved`. `04-design-review.md` is `approved` with conditions C-1..C-7. `06-implementation.md` is `completed`. All of them conform to their schemas.
- Scope check (C-1 c, plan section 6):
  - `git status --porcelain src` shows exactly 3 `D` (`ClockConfig.java`, `web/JsonConfig.java`, `web/StrictJsonTest.java`), 47 `M` and 1 `??` (`model/NoteSummary.java`).
  - There are no renames. `favicon.svg` is untouched.
  - `git diff --quiet pom.xml` succeeds, so `pom.xml` is unchanged. `git status --porcelain pom.xml data` is empty.
  - Outside `src/`, only the run directory and framework files under `.claude/` differ. Those are not part of this implementation.
- C-7 is verified in code.
  - `NoteController.create` binds `@Valid @RequestBody NoteRequest` and `@RequestHeader(name = "Idempotency-Key", required = false)` (`NoteController.java:49-51`).
  - The key check is the first statement (`:53-55`).
  - `src/main/java` contains no `@Validated`, `@Pattern` or `@NotBlank`. I confirmed this with grep, and a reflection test also guards it (`NoteControllerTest.java:241-254`).
- Confirmation run (reviewer, for confirmation only): `mvn -q -B test -DexcludedGroups=browser`. Exit code **0**. Surefire reports from this run: **253 tests, 0 failures, 0 errors, 0 skipped** over 15 classes, which matches the developer's evidence. Performance output from this run, in ms (min/median/max): create 6/8/10, list(1040) 7/9/12, view 3/5/8, update 4/6/8, delete 3/4/5. I did **not** run the browser suite or start the application, and I did not touch `./data` or `data/notes-v2.mv.db` (C-4).

## 2. Files Reviewed

Taken from `git status --porcelain src` (51 entries).

Deleted (3):
- `src/main/java/org/example/notes/ClockConfig.java`
- `src/main/java/org/example/notes/web/JsonConfig.java`
- `src/test/java/org/example/notes/web/StrictJsonTest.java`

New (1):
- `src/main/java/org/example/notes/model/NoteSummary.java`

Modified, main (22):
- `NotesApplication.java`
- `model/Note.java`
- `validation/NonBlankText.java`, `validation/NonBlankTextValidator.java`
- `persistence/NoteRepository.java`, `persistence/IdempotentInsert.java`, `persistence/JdbcNoteRepository.java`
- `service/NoteService.java`, `service/CreateResult.java`, `service/NoteNotFoundException.java`, `service/IdempotencyConflictException.java`
- `web/NoteController.java`, `web/NoteRequest.java`, `web/ApiError.java`, `web/GlobalExceptionHandler.java`, `web/InvalidIdempotencyKeyException.java`, `web/LocalRequestFilter.java`
- `resources/application.properties`, `resources/schema.sql`
- `resources/static/index.html`, `resources/static/app.js`, `resources/static/style.css`

Modified, tests (25):
- `ContextLoadsTest`, `NotesApiIntegrationTest`, `PackageStructureTest`, `PerformanceTest`, `PersistenceRestartTest`, `StaticUiGuardTest`, `TestIsolationTest`
- `browser/BrowserLaunchPolicyTest`, `BrowserLaunchTest`, `BrowserMatrix`, `BrowserReport`, `BrowserSession`, `BrowserSpec`, `BrowserTestSupport`, `NotesUiBrowserTest`
- `persistence/JdbcNoteRepositoryTest`
- `service/FakeNoteRepository`, `service/NoteServiceTest`
- `web/FilterRandomPortTest`, `GlobalExceptionHandlerTest`, `LocalMockMvcConfig`, `LocalRequestFilterTest`, `NoteControllerTest`, `NoteRequestValidationTest`
- `src/test/resources/application.properties`

Depth of review:
- I read all main files in full.
- For `application.properties` (main and test), `schema.sql` and `LocalRequestFilter.java`, I also read `git diff` to confirm the changes are comment or Javadoc only. They are: property keys and values are unchanged, and the DDL is byte-identical.
- For the browser support classes (`BrowserMatrix`, `BrowserReport`, `BrowserSession`, `BrowserSpec`, `BrowserLaunchPolicyTest`, `BrowserLaunchTest`) and for `LocalRequestFilterTest` and `FilterRandomPortTest`, I only sampled the code. Their subject code is unchanged or test-only, and the developer recorded their runs.

## 3. Checklist

| Review Area | Status | Findings |
|---|---|---|
| Correctness | Pass with findings | REQ-001..REQ-028 are implemented as designed. The create check order (architecture 7, rows 1-8) holds by construction, and each row has a test. The fingerprint follows D-17 exactly (`ByteBuffer` is big-endian by default, and `putChar` writes UTF-16 code units). The keyed insert is atomic and re-reads once on a duplicate key. `created_at` is UTC (D-5). The list is title-only and newest first. PUT validates before the existence check. UI gaps: CR-001 (details panel left visible after an update-404) and CR-002 (Edit pre-fill race). |
| Security | Pass | There are no secrets in code or configuration. SQL is parameterised everywhere (the test helper `count(table)` uses constant table names only). The UI writes only through `textContent`, with no inline script or style, and the CSP is enforced. `LocalRequestFilter` logic is unchanged (Javadoc-only diff). Loopback binding, H2 console and multipart settings are unchanged. D-18 holds: there are only two log statements in `src/main`, and the database branch logs class names, SQL state and vendor code only (`GlobalExceptionHandler.java:101-107`). No `logging.level` is set. Sentinel tests cover this. Minor logging gap: CR-004. |
| Error handling | Pass with findings | One `ApiError` shape is used for 400/404/405/406/409/415/500 and for filter rejections. Integrity violations give 500 (D-15). Not-found is reported through `Optional`/`boolean` in persistence and through exceptions from the service upward. UI: values are kept on 400, 409, 5xx and network failure, and key handling matches architecture 6.2. Gaps: CR-001, CR-004. |
| Test coverage | Pass with findings | There are tests for the happy path, not-found, missing fields, invalid input (blank, invisible-only, oversize, wrong type, malformed JSON, wrong media type, bad ids), failure propagation, concurrency, restart and compatibility, performance and the business rules (BR-001..004). Each class Javadoc and each `@DisplayName` carries REQ IDs. Determinism: no `Thread.sleep`, all awaits are bounded (`await(10, SECONDS)` and `Future.get(10, SECONDS)`), concurrency assertions do not depend on scheduling, `created_at` is checked by bracketing, Playwright has a 10 s assertion timeout, and tests use in-memory or `@TempDir` databases. Gaps: CR-001 (no test with the details panel open on an update-404), CR-003 (invisible test literals). |
| Code clarity | Pass with findings | Names are meaningful, methods are short, and classes have one responsibility each. Javadoc traces to REQ/D IDs. The C-7 warning is stated in the `NoteController` Javadoc. Gap: CR-003 (invisible literals in test source). |
| DRY | Pass | Validation rules live once, on the server (D-11). `ApiError` construction is centralised in `GlobalExceptionHandler.build`. The UI's error display is centralised in `failure`/`describeError`. Minor test-helper repetition (the HTTP `send` helper exists in both `NotesApiIntegrationTest` and `PerformanceTest`) is acceptable for independent test classes. |
| Dependency safety | Pass | `pom.xml` is unchanged (confirmed with `git diff --quiet`): Java release 26, Boot parent 4.2.0, H2 2.5.252, gson 2.15.0 (still unused, guarded by `PackageStructureTest.mainCodeDoesNotUseGson`), Playwright 1.65.1. No dependency was added. `OutputCaptureExtension` and Playwright `Route.fetch()` come from existing dependencies. I am claiming no vulnerability, because I have no evidence of one. |

### C-condition and decision checks

| Item | Result | Evidence |
|---|---|---|
| C-1 (a) base commit, clean start | Pass | HEAD = `b254568...`. The TASK-001 record is in 06 section 5. |
| C-1 (b)/(c) dispositions, only 3 deletions, no renames | Pass | 3 D / 47 M / 1 new. No `R` entries. `favicon.svg` is unchanged. |
| C-1 (d) tests with each task | Pass | 06 section 6, one row per task. Deviation 1 is assessed below. |
| C-2 matching content | Pass | `LocalRequestFilter` logic and the DDL are unchanged, which is acceptable under C-2. |
| C-4 real-data safeguard | Pass | The test properties use `jdbc:h2:mem:`. `PersistenceRestartTest` and `PerformanceTest` pass an explicit `@TempDir` URL on the command line. `TestIsolationTest` does not touch the file. I ran no app start. |
| C-5 409 path recorded | Pass (from the code) | `NotesUiBrowserTest.java:384-397` implements `route.fetch()` then `route.abort()`. The test asserts that the second key equals the first, which proves a real server 409. It prints `409-SCENARIO real-409`. I did not run the browser suite myself; that evidence is the developer's. |
| C-6 limitation note and documenting case, sentinel-only log tests | Pass | `NonBlankTextValidator.java:14-16`. The U+FE0F case is in `NoteRequestValidationTest`. No test asserts an empty log. |
| C-7 create check order | Pass | See section 1. |
| D-4, D-5, D-6, D-8, D-9, D-15, D-16, D-17, D-18 | Pass | All are implemented as approved. D-8 and R-12 have documenting tests. |
| REQ-029 (qualitative, Q-012) | Acceptable | It is a simple single page with one form for create and edit, a clear heading switch ("New note" / "Edit note"), separate `role=status` and `role=alert` regions, per-field messages with `aria-invalid` and `aria-describedby`, an empty state, confirm-before-delete, Save disabled while a request is in flight, and readable styling with `pre-wrap` details. Improvement: CR-005 (accessible names for repeated list buttons). |
| REQ-032 (qualitative, Q-012) | Acceptable | The layering matches architecture section 2 and `PackageStructureTest` guards it. Classes are small and single-purpose. The persistence port reports not-found without exceptions. No dead code remains (`ClockConfig`, `JsonConfig` and the unkeyed create path are removed). The only layering exception is the documented `java.sql.SQLException` import in `web` (deviation 2). |

### Assessment of developer deviations (06 section 9)

| # | Deviation | Assessment |
|---|---|---|
| 1 | The old tests of TASK-006..008 were rewritten before the TASK-003..005 test runs, because the old tests no longer compiled | **Accepted.** The plan anticipated this (R-P1, section 2 compile note). All affected files are in the Gate 2 list. Results are recorded per task, and the first failing runs are reported honestly. |
| 2 | `PackageStructureTest` allows exactly `import java.sql.SQLException;` in `web` | **Accepted.** D-18 needs the SQL state and vendor code, which only `SQLException` exposes. The exception is exact-match, so other `java.sql`, `javax.sql` and JDBC imports stay forbidden. It is used only for reading log fields, not for database access. Informational note CR-009. |
| 3 | `TestIsolationTest` no longer reads the timestamp of `data/notes-v2.mv.db` | **Accepted and required by C-4.** The guard still checks the configured URL, the actual connection URL and the test properties file. The contexts started outside Spring test support (`PersistenceRestartTest`, `PerformanceTest`) set an explicit `@TempDir` URL. |
| 4 | Documenting tests for D-8 (number accepted as text) and R-12 (old fingerprint gives 409) | **Accepted.** They document approved behaviour changes and add no requirement. |
| 5 | Main and test `application.properties` and `schema.sql` changed by comments only; `LocalRequestFilter` by Javadoc only | **Verified** in `git diff`: no key, value, DDL statement or code line changed. |

## 4. Findings

| Finding ID | Severity | File / Location | Description | Impact | Recommendation | Resolution status |
|---|---|---|---|---|---|---|
| CR-001 | Low | `src/main/resources/static/app.js:329-332` (`save`, branch `result.status === 404 && updatingId !== null`); test gap in `src/test/java/org/example/notes/browser/NotesUiBrowserTest.java:606-629` | When an update returns 404 (the note was deleted elsewhere), the UI shows the alert, resets the form and reloads the list. It does **not** hide the details panel if that panel shows the deleted note. Architecture section 10 row "Note not found" says "Hide details". The other 404 paths (`startEdit:234-236`, `viewNote:254`, `deleteNote:281-283`) do hide it. The browser test for this path never opens the details panel first, so the gap is not caught. | After REQ-017, the details panel keeps showing a note that no longer exists until the user closes it. This partly contradicts REQ-010 ("after delete, the note is gone"). There is no data impact. | In that branch, add `if (detailShows(updatingId)) { detail.hidden = true; }`. Extend the browser scenario (or add one) that views the note, starts Edit, deletes it through the API, saves, and asserts that `#detail` is hidden. | open |
| CR-002 | Low | `src/main/resources/static/app.js:224-247` (`startEdit`) and `:316` (`resetForm` after a create in flight) | `startEdit` awaits `GET /api/notes/{id}` and then unconditionally overwrites the form values, `editingId` and the heading. Three cases follow: (a) text typed after clicking Edit but before the response arrives is silently replaced; the developer hit exactly this in 3 browser tests (06 section 6) and fixed the tests, not the UI; (b) two quick Edit clicks on different notes can resolve out of order, so the form shows whichever note answered last; (c) clicking Edit while a create is in flight lets the create's success path call `resetForm()` and drop edit mode. | Rare locally, because the GET takes a few ms. When it happens, the user's typed input is lost or the wrong note is in the form. The data stays consistent, because the form always matches `editingId`. This is a usability and robustness point for REQ-012 and REQ-028. | Ignore stale pre-fill responses with a request token (`const token = ++editSeq; ... if (token !== editSeq) return;`), and/or disable the inputs and Save while the pre-fill is loading (`saving`-style flag). Do not start Edit while `saving` is true. Add one browser test that types while the pre-fill GET is held by a route, then releases it, and asserts the agreed behaviour. | open |
| CR-003 | Low | `src/test/java/org/example/notes/web/NoteRequestValidationTest.java`, `@ValueSource` arrays and literals at source lines 73-74, 80-81, 88-89, 95-96, 110, 123, 132, 174 | The blank and invisible test values are embedded as **literal** invisible characters: U+200B, U+FEFF, U+00AD, NBSP, U+2003, U+3000, U+2028, U+2060, U+200D and U+FE0F. The bytes confirm this, for example `e2 80 8b`, `ef bb bf` and `c2 ad`. Only U+0000 is written as an escape. `NoteControllerTest` and `NotesApiIntegrationTest` correctly use `\u` escapes. | A reviewer cannot see which characters are tested. An editor, formatter or git filter that strips a BOM or normalises NBSP would silently change a case, for example a U+FEFF-only value becoming `""`. That test would still pass while no longer testing D-16. The source also contains a mid-file U+FEFF. This affects maintainability (REQ-032) and the reliability of the D-16 evidence. | Replace every invisible literal with a `\uXXXX` escape (for example `"​"`, `"﻿"`, `"­"`, `" "`, `" "`, `"　"`, `" "`, `"⁠"`, `"‍"`, `"️"`). Optionally use escapes for the emoji too. Keep the explanatory comments. | open |
| CR-004 | Low | `src/main/java/org/example/notes/web/GlobalExceptionHandler.java:43-47` (`handleExceptionInternal`) | Every exception handled by `ResponseEntityExceptionHandler` is routed through this override, which builds the `ApiError` without logging. That includes framework exceptions that map to **5xx**, such as `HttpMessageNotWritableException`, `MissingPathVariableException`, `ConversionNotSupportedException` and `AsyncRequestTimeoutException`. D-18 item (3) says unexpected exceptions are logged. Only exceptions that reach `handleUnexpected` are logged. | A server-side defect that surfaces as one of these 500s leaves no log trace, which makes local diagnosis harder. There is no security impact, and no note text is exposed. | In `handleExceptionInternal`, when `statusCode.is5xxServerError()`, log the exception by the same D-18 rule as `handleUnexpected` (extract a shared `logServerError(Exception)` method). Client errors stay unlogged. Add one `GlobalExceptionHandlerTest` case, for example a mocked service result that cannot be written, asserting the class name is in the captured log. | open |
| CR-005 | Low | `src/main/resources/static/app.js:150-188` (`button`, `renderNotes`) | Every list entry has buttons with the same accessible names, "View", "Edit" and "Delete". Assistive-technology users navigating by buttons hear identical labels without knowing which note they apply to. | This is a usability and accessibility weakness against the qualitative REQ-029, and REQ-034 (modern browsers include their accessibility trees). It does not affect function. | Give each button an `aria-label` that includes the title, for example `b.setAttribute("aria-label", label + " note: " + note.title)` (set as an attribute, so not HTML). Alternatively, associate the buttons with the title element through `aria-describedby`. Browser tests that locate buttons by role and name may need their locators adjusted. | open |
| CR-006 | Informational | `src/main/java/org/example/notes/service/NoteService.java:36-38` | The service's own key guard (`null` or blank -> `IllegalArgumentException`) is weaker than the controller pattern, and it is unreachable from the web layer. If it were reached, it would surface as a logged 500. | None today. It is defensive code. | No change required. Optionally document that the controller is the authoritative key validator. | wont_fix (accepted) |
| CR-007 | Informational | `src/main/java/org/example/notes/persistence/JdbcNoteRepository.java` with the cascade in `schema.sql`; documented by `NotesApiIntegrationTest.deletingTheNoteReleasesItsKey` | After a note is deleted, its key row is gone (cascade, D-5). A later retry with the same key and content therefore creates a new note with 201 instead of replaying. This is a direct, approved consequence of D-5, and the key is random per submission. | Negligible. It needs a lost response, a delete and then a retry. | None. Recorded for transparency. | wont_fix (accepted design) |
| CR-008 | Informational | `target/surefire-reports/` (build output, not source) | Stale reports remain from earlier runs: `TEST-org.example.notes.web.StrictJsonTest.xml` (08:45, from a deleted test, 10 tests) and the browser reports from the developer's run (13:29-13:30). A naive sum over the directory gives 363 instead of 253 for the non-browser suite. | Risk that the verifier miscounts evidence. | Verifier: count only the reports written by the current run, or run `mvn clean test ...` (this deletes only `target/`). Record the counts from the Maven summary. | open (for verifier-release) |
| CR-009 | Informational | `src/test/java/org/example/notes/PackageStructureTest.java:51-60`; `GlobalExceptionHandler.java:21` | The `web` layer imports `java.sql.SQLException` (deviation 2) to read the SQL state and vendor code for the D-18 log line. | A narrow, documented layering exception. It gives no database access. | None. Accepted. | wont_fix (accepted) |

Severity counts: Critical 0, High 0, Medium 0, Low 5 (CR-001..CR-005), Informational 4 (CR-006..CR-009).

## 5. Missing Tests

- Browser: an update-404 while the details panel shows the same note; `#detail` must end up hidden (CR-001).
- Browser: typing into the form while the Edit pre-fill GET is still pending, plus a second Edit click before the first pre-fill resolves (CR-002). Add this only once the agreed UI behaviour is implemented.
- Web slice: a framework-mapped 5xx (for example `HttpMessageNotWritableException`) must be logged by class name (CR-004).
- Everything else the plan requires is present. Happy path, not-found, missing fields, invalid input, failure propagation and the business rules are all covered.

## 6. Security Concerns

- No secrets, tokens or credentials are in the diff. `.env`, `.mcp.json`, `/data/` and `*.mv.db` are not touched.
- SQL is parameterised everywhere. XSS is prevented by `textContent`-only rendering, CSP `default-src 'self'; frame-ancestors 'none'` and `nosniff`. `StaticUiGuardTest` and the browser test `html_looking_title_is_displayed_as_text` guard this.
- D-18 holds for the realistic path: database exceptions are never logged by message or stack trace, and the sentinel tests prove it. Bodies and note text are never logged. One minor non-security gap: framework 5xx errors are not logged at all (CR-004).
- The `LocalRequestFilter` behaviour is unchanged (Host/Origin guard, duplicate Origin rejected, `null` origin rejected, port checked against the real local port).
- C-4 / D-19: no test opens `./data`, and the reviewer did not start the app.
- No security finding above Informational.

## 7. Dependency Concerns

- None. `pom.xml` is unchanged, and no dependency, plugin, Java release or project-structure change was made. gson stays declared but unused (D-12; removal would need separate user approval). I make no vulnerability claim because I have no evidence of one.

## 8. Required Corrections

There is no blocking correction. The Low findings are recommended. They can be fixed in a developer iteration before verification, or carried as known limitations into the PR package if the user prefers:

1. CR-001: hide the details panel on update-404 and add the browser assertion.
2. CR-002: guard the Edit pre-fill against stale or overwriting responses and add a test.
3. CR-003: replace the invisible literals in `NoteRequestValidationTest` with `\u` escapes.
4. CR-004: log framework-mapped 5xx errors under the D-18 rule and add a test.
5. CR-005: give the list action buttons accessible names that include the note title.

For verifier-release: CR-008 (count only current-run reports). The browser suite evidence (100 tests, real 409, all four channels) is the developer's. It must be re-executed at verification, because this review did not run it.

## 9. Final Recommendation

- Status: **approved**
- Iteration: 1 of 3
- Unresolved Critical: 0
- Unresolved High: 0
- Open non-blocking: CR-001..CR-005 (Low), CR-008 (Informational, verifier). Accepted: CR-006, CR-007, CR-009.
- Test evidence by the reviewer: `mvn -q -B test -DexcludedGroups=browser`, exit code 0, 253 run, 0 failures, 0 errors, 0 skipped (Surefire reports of this run). The browser suite was not run by the reviewer.
- Next agent: `verifier-release` (or `developer` first, if the orchestrator or user chooses to fix CR-001..CR-005 before verification; any fix would then need review iteration 2).

## 10. Iteration 2 (re-review of the CR-001..CR-005 rework)

### 10.1 Review Summary

- Result: **approved** (iteration 2 of 3). All five Low findings from iteration 1 are resolved. The rework adds no Critical, High or Medium finding. It adds two new Low findings (CR-010, CR-011) and one Informational finding (CR-012). None of them blocks verification.
- Input: `06-implementation.md` section 11 and the actual working tree. HEAD is still `b254568af46af1e7fd131435be57d71a718e40a4`. I read the six rework files in full or in their changed regions: `app.js` in full, `GlobalExceptionHandler.java` in full, the escaped `@ValueSource` region of `NoteRequestValidationTest`, the new `GlobalExceptionHandlerTest` case, the two new `StaticUiGuardTest` guards, and the four affected `NotesUiBrowserTest` scenarios plus the `button(...)` helper.
- Rework scope check:
  - Only the six declared files have a modification time after the iteration-1 review was written. Every other `src/` file is older.
  - `git status --porcelain src` still shows exactly 3 `D` (`ClockConfig.java`, `web/JsonConfig.java`, `web/StrictJsonTest.java`), 47 `M` and 1 `??` (`model/NoteSummary.java`), with no renames.
  - `git diff --quiet pom.xml` succeeds. `git status --porcelain pom.xml data` is empty before and after my test run.
- C-7 is still intact. `NoteController.create` (`:49-55`) binds `@Valid @RequestBody NoteRequest` and `@RequestHeader(required = false)`, and the key check is still the first statement. Grep finds no `@Validated`, `@Pattern` or `@NotBlank` in `src/main/java`. `NoteController.java` was not touched by the rework.
- D-18 still holds. `src/main` has exactly three log statements, all in `GlobalExceptionHandler`:
  - `:99` logs unexpected non-database exceptions. It is unchanged.
  - `:106-107` is the new framework-5xx line. It logs the exception class name and the root-cause class name only.
  - `:112-116` is the database line. It is unchanged.
  - In my run, the new line printed `Server error handled by the framework: org.springframework.http.converter.HttpMessageNotWritableException (root cause java.lang.ClassCastException)`. The log contains no exception message ("cannot be cast" and "Could not write" both occur 0 times) and no sentinel.
- Non-ASCII check: `NoteRequestValidationTest.java`, `app.js` and `GlobalExceptionHandler.java` each contain 0 non-ASCII bytes (`tr -d '\000-\177' | wc -c`).

### 10.2 Per-finding verification

| CR | Iteration-2 status | Evidence |
|---|---|---|
| CR-001 | **resolved** | `app.js:367-373`: the update-404 branch now hides `#detail` when `detailShows(updatingId)`, then calls `resetForm()` and reloads. The order is correct because `detailShows` reads `detail.dataset`, not `editingId`. `NotesUiBrowserTest.java:615-640` now opens View first, asserts `#detail` is visible, and after the 404 asserts that `#detail` is hidden. |
| CR-002 | **resolved** (see CR-011 for a side effect) | `app.js:243-285`. Each Edit takes a token (`++editSeq`) and locks the inputs and Save (`setLoadingEdit(true)`). A stale response returns early, and its `finally` does not unlock because the token no longer matches. `resetForm()` (`:226-235`) bumps the token and unlocks, so Cancel, a successful save, or a 404 reset invalidates a pending pre-fill. `startEdit` is a no-op while `saving` (case c), and `save` returns early while `loadingEdit` (`:332`). On the success path, the form is unlocked before `focus()`, so focus works in every browser. The browser tests at `:646-678` (locked while pending, then values and enabled after release) and `:682-714` (second Edit wins, the stale first response is released and ignored) cover cases (a) and (b). The `StaticUiGuardTest.editPrefillGuardsAgainstStaleResponses` guard pins the mechanism. I traced the edge cases: two pending pre-fills followed by Cancel ends unlocked with nothing applied; a 404 on a pre-fill unlocks before it alerts. |
| CR-003 | **resolved** | `NoteRequestValidationTest.java:73-74, 80-81, 88-89, 95-96, 110, 123, 132, 174` now use `\uXXXX` escapes only. Every character listed in iteration 1 is present (U+200B, U+FEFF, U+00AD, U+00A0, U+2003, U+3000, U+2028, U+2060, U+200D, U+FE0F; emoji as surrogate pairs). The file has 0 non-ASCII bytes. Java unicode-escape preprocessing is safe here because none of these characters is a Java line terminator (` ` is not one). The class still runs 58 tests, all passing. |
| CR-004 | **resolved** (see CR-010 for a test-precision note) | `GlobalExceptionHandler.java:43-51`: `handleExceptionInternal` calls `logFrameworkFailure(ex)` only when `statusCode.is5xxServerError()`, and the method logs class names only (`:104-108`). 4xx responses are still not logged. The Javadoc (`:28-31`) is updated. The new test `GlobalExceptionHandlerTest.frameworkMapped5xxIsLoggedByClassNameOnly` (`:294-303`) asserts the 500 `ApiError` shape and that the class name is logged. The developer recorded a mutation check (the test fails when the call is removed). I did not repeat it. |
| CR-005 | **resolved** | `app.js:156-168` sets an optional `aria-label` with `setAttribute`, so it is text and not HTML. `renderNotes` (`:183-197`) passes `"View note: " + note.title` and the matching Edit and Delete labels. The visible text is unchanged. CSP and XSS posture are unaffected. The browser test at `:720-735` checks the exact names and the visible text. The guard `listButtonsHaveAccessibleNamesWithTheTitle` pins the code. The `button(...)` test helper (`:56-62`) uses a `^<Action> note: ` prefix only for list actions and still uses exact names for Save and Cancel. Every existing call site scopes it to `itemWithTitle(...)` or `#note-form`, so it stays unambiguous. |
| CR-006, CR-007, CR-009 | wont_fix (unchanged) | Not affected by the rework. |
| CR-008 | **resolved** | Both the developer and I ran `mvn -B clean test`. `target/surefire-reports` now holds exactly the 15 non-browser report files from my run, so no stale reports remain. Verifier-release must still count from the current run after its own browser run. |

### 10.3 Findings (consolidated, current status)

| Finding ID | Severity | File / Location | Description | Impact | Recommendation | Resolution status |
|---|---|---|---|---|---|---|
| CR-001 | Low | `static/app.js` save update-404 branch | See section 4 | - | - | resolved (iteration 2) |
| CR-002 | Low | `static/app.js` `startEdit` | See section 4 | - | - | resolved (iteration 2) |
| CR-003 | Low | `web/NoteRequestValidationTest.java` | See section 4 | - | - | resolved (iteration 2) |
| CR-004 | Low | `web/GlobalExceptionHandler.java` `handleExceptionInternal` | See section 4 | - | - | resolved (iteration 2) |
| CR-005 | Low | `static/app.js` `button`, `renderNotes` | See section 4 | - | - | resolved (iteration 2) |
| CR-006 | Informational | `service/NoteService.java:36-38` | See section 4 | - | - | wont_fix (accepted) |
| CR-007 | Informational | `JdbcNoteRepository` / cascade | See section 4 | - | - | wont_fix (accepted design) |
| CR-008 | Informational | `target/surefire-reports/` | See section 4 | - | - | resolved (clean build in iteration 2) |
| CR-009 | Informational | `PackageStructureTest.java:51-60` | See section 4 | - | - | wont_fix (accepted) |
| CR-010 | Low | `src/test/java/org/example/notes/web/GlobalExceptionHandlerTest.java:285-303` (`Unserializable`, `frameworkMapped5xxIsLoggedByClassNameOnly`) | The test assumes that Jackson fails with "No serializer found" (an empty bean). In fact the controller's declared return type is `List<NoteSummary>`, so Jackson fails with a `ClassCastException`, which my run's log line confirms (`root cause java.lang.ClassCastException`). The assertion `doesNotContain("No serializer found")` is therefore vacuous. The sentinel is never serialised on either path, so that assertion does not probe a leak path either. The positive assertion (class name logged) and the 500 `ApiError` shape are valid, and I checked by grep that the actual message ("cannot be cast", "Could not write JSON") is not logged. | The test proves that the 5xx is logged. It does not prove that the exception message is excluded, so a future change to `logFrameworkFailure` that appended `ex.getMessage()` would not be caught. There is no runtime impact, and the production code is correct. | Assert the absence of text from the real exception message, for example `doesNotContain("cannot be cast")` and `doesNotContain("Could not write")`, or the `Unserializable` class's simple name if it appears only in the message. Correct the Javadoc comment on `Unserializable`. | open (non-blocking) |
| CR-011 | Low | `src/main/resources/static/app.js:219-235` (`setLoadingEdit`, called from `resetForm`) together with the Cancel handler at `:387-391` | `resetForm()` now always calls `setLoadingEdit(false)`, which sets `saveButton.disabled = false`. If the user clicks Cancel while a save is in flight (Cancel is never disabled), Save becomes enabled again even though `saving` is still `true`. Before the rework, `resetForm` did not touch the Save button. | Visual state only. A second click is still blocked by the `saving` guard (`:332`), so no duplicate request is possible (REQ-005 is still met). The "Save disabled while a request is in flight" cue that iteration 1 credited under REQ-029 can be briefly wrong. | In `setLoadingEdit`, use `saveButton.disabled = loading || saving;`. Optionally add a browser assertion that holds a POST, clicks Cancel, and expects Save to stay disabled. | open (non-blocking) |
| CR-012 | Informational | `src/main/resources/static/app.js:243-247` and `:305-327` | Two edge interactions are left as they are. (a) An Edit click during an in-flight save is silently ignored, with no message. (b) Deleting note X while X's pre-fill is pending does not invalidate that pre-fill (`editingId` is not yet X). If the GET was answered before the delete, the form enters Edit mode for a deleted note, and the next Save follows the update-404 path (now correct after CR-001). | Negligible locally. There is no data impact, and every path ends consistent. | None required. Optionally bump `editSeq` in `deleteNote` when the deleted id matches the pending pre-fill. | wont_fix (accepted) |

Severity counts (iteration 2, open): Critical 0, High 0, Medium 0, Low 2 (CR-010, CR-011, both non-blocking), Informational 0 open. CR-012 is accepted, and CR-006, CR-007 and CR-009 stay accepted.

### 10.4 Checklist (iteration 2 delta)

| Review Area | Status | Notes |
|---|---|---|
| Correctness | Pass with findings | CR-001 and CR-002 are fixed. I traced the state machine (tokens, lock and unlock, the saving and loading guards) with no logic error found. CR-011 is a visual-state side effect only. |
| Security | Pass | `aria-label` is set with `setAttribute`, and the UI still writes with `textContent` only. The new log line holds class names only (D-18), and I confirmed this in the actual output. No secret is in the diff. |
| Error handling | Pass | Framework-mapped 5xx errors are now logged. 4xx errors are still not logged. The pre-fill error path unlocks the form before it shows the alert. |
| Test coverage | Pass with findings | There are new tests for all five CRs. CR-010 is a weak negative assertion. There is no browser test for Cancel during a pending pre-fill, or during an in-flight save (CR-011). This is optional. |
| Code clarity | Pass | The comments in `app.js` explain the token and lock mechanism. The handler Javadoc is updated. One minor point: the Javadoc line at `GlobalExceptionHandler.java:29` exceeds the file's usual wrapping (cosmetic, not filed). |
| DRY | Pass | Log formatting reuses `rootCause`. The `button(...)` helper is extended rather than duplicated. |
| Dependency safety | Pass | `pom.xml` is unchanged. No dependency was added. |

### 10.5 Missing Tests (iteration 2)

- Optional: a precise negative assertion on the real exception message in the framework-5xx test (CR-010).
- Optional: a browser check that Save stays disabled after Cancel during an in-flight save (CR-011).
- Nothing else is missing. Each of CR-001..CR-005 has a test.

### 10.6 Security and Dependency Concerns (iteration 2)

- Security: none. The new log line is limited to class names, as confirmed in the actual output. The `aria-label` values are set as attributes (text). No secret is in the diff.
- Dependencies: none. `pom.xml` is unchanged.

### 10.7 Test evidence (reviewer, iteration 2)

- Command: `mvn -B clean test -DexcludedGroups=browser`
- Exit code: **0**, `BUILD SUCCESS`
- Maven summary: **Tests run: 256, Failures: 0, Errors: 0, Skipped: 0**
- Per class: BrowserLaunchPolicyTest 6, ContextLoadsTest 3, NotesApiIntegrationTest 26, PackageStructureTest 7, PerformanceTest 1, JdbcNoteRepositoryTest 25, PersistenceRestartTest 6, NoteServiceTest 23, StaticUiGuardTest 18, TestIsolationTest 3, FilterRandomPortTest 2, GlobalExceptionHandlerTest 23, LocalRequestFilterTest 28, NoteControllerTest 27, NoteRequestValidationTest 58. This matches 06 section 11.
- Performance output, in ms (min/median/max): create 3/3/4, list(1040) 3/4/11, view 2/3/4, update 3/4/5, delete 1/2/3.
- I did **not** run the browser suite or start the application, and I did not touch `./data/notes-v2` or `data/notes-v2.mv.db`. `git status --porcelain pom.xml data` was empty after the run. The browser evidence (112 run, 0 failures, `409-SCENARIO real-409` in all four browsers) is the developer's, and verifier-release must re-execute it.

### 10.8 Required corrections

None are blocking. CR-010 and CR-011 are small recommended fixes. The orchestrator or user can have them fixed in a short developer pass, which would need review iteration 3, the last one, or carry them as known limitations into the PR package.

### 10.9 Final Recommendation (iteration 2)

- Status: **approved**
- Iteration: 2 of 3
- Unresolved Critical: 0
- Unresolved High: 0
- Resolved in this iteration: CR-001, CR-002, CR-003, CR-004, CR-005, CR-008
- Open, non-blocking: CR-010 (Low, test), CR-011 (Low, UI visual state)
- Accepted: CR-006, CR-007, CR-009, CR-012
- Next agent: `verifier-release`. The alternative is `developer` for CR-010 and CR-011, followed by review iteration 3.
