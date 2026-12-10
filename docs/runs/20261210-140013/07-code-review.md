---
run_id: "20261210-140013"
stage: code-review
agent: code-reviewer
iteration: 1
max_iterations: 3
verdict: approve-with-conditions
created: "2026-12-10"
---

# Code Review, iteration 1

Verdict: **approve-with-conditions**. There are 0 Blocking and 0 Major findings. There are 6 Minor findings. The conditions are listed in section 6.

## 1. Evidence obtained (executed by the reviewer)

| Check | Command | Result |
|---|---|---|
| Full test run | `mvn -B clean test` (project root) | Exit code 0, BUILD SUCCESS, 52.8 s. Tests run: 232, Failures: 0, Errors: 0, Skipped: 0. This matches the claim in 06-implementation.md. |
| Browser matrix | Output of the run above | `BROWSER-REPORT run` lines for chromium 159.0.8154.6 (required), firefox 159.0 (required), msedge 158.0.4370.61 (optional) and chrome 158.0.8127.108 (optional). Playwright 1.65.1. All four browsers ran and none was skipped. BrowserLaunchTest ran 4 tests and NotesUiBrowserTest ran 44. |
| Performance | Output of the run above | `PERFORMANCE timings (ms) with 1000 seeded notes: {create=8, list(1001)=8, view=2, update=3, delete=1}`, against a 2000 ms limit. |
| Smoke script | `powershell -NoProfile -File scripts/smoke-test.ps1` | Exit code 0, 24 checks, 0 failed. The checks covered `java -jar`, restart persistence on the same DB, "already in use" on an occupied port, `mvn spring-boot:run` and the 400 and 404 error paths. It used a temporary DB, and the temp work dir is deleted afterwards. |
| Dependency tree | `mvn -B dependency:tree` | Matches the approved set (see section 5). |
| Data isolation | `ls -la data` before and after both runs | `data/notebook.mv.db` and `notebook.trace.db` are unchanged (mtime 2026-11-26). No `notes-v2*` file exists, so tests and smoke never touched `./data`. |
| Secrets scan | grep for password, secret, token and api key in `src` and `scripts`; `git ls-files` for `.env` and `.mcp` | The only hit is the test string "secret internal detail" in GlobalExceptionHandlerTest, which asserts the string is not leaked. `.mcp.json.example` is the only tracked match. `.gitignore` covers `.env`, `.mcp.json` and `/data/`. |

Not checked:
- Known-vulnerability status of Tomcat 11.0.27, Hibernate Validator 9.1.6, H2 2.5.252, Jackson 3.1.8 and Playwright 1.65.1. There is no scanner or CVE feed in this environment, and I make no vulnerability claim in either direction.
- Behaviour on non-Windows OSes.
- A manual run of the UI. Browser behaviour is covered only through the executed Playwright tests.
- Flakiness over repeated runs. The suite was run once.

## 2. Files reviewed

Main code (all read in full):
- `NotesApplication`, `Note`
- `NoteRepository`, `JdbcNoteRepository`
- `NoteService`, `NoteNotFoundException`
- `NonBlankText`, `NonBlankTextValidator`
- `NoteRequest`, `NoteController`, `ApiError`, `GlobalExceptionHandler`, `JsonConfig`, `LocalRequestFilter`
- `application.properties`, `schema.sql`
- `static/index.html`, `app.js`, `favicon.svg`, `style.css` (the first part)

Tests:
- The browser package: Matrix, Spec, Session, Report, TestSupport, LaunchTest, LaunchPolicyTest, NotesUiBrowserTest
- `TestIsolationTest`, `PackageStructureTest`, `StaticUiGuardTest`, `PerformanceTest`, `PersistenceRestartTest`
- `LocalRequestFilterTest`, `LocalMockMvcConfig`, `FilterRandomPortTest`, `StrictJsonTest`
- Section-skimmed: the test names in `GlobalExceptionHandlerTest`, `NoteControllerTest` and `NotesApiIntegrationTest`.

Also read:
- `pom.xml` and its diff
- `scripts/smoke-test.ps1`
- `git status` for the removal of the old code

## 3. Checklist results

| Area | Result |
|---|---|
| Correctness | Pass. CRUD, ordering (id DESC), and 201 with Location. PUT validation runs before the not-found check (tested). Zero and negative ids return 404, and non-numeric or overflowing ids return 400. Values are stored untrimmed. `NonBlankText` rejects NBSP and Unicode space-only values. Schema CHECK constraints back this up. |
| Security | Pass. `server.address=127.0.0.1` (CON-001). H2 console is off and `/h2-console` returns 404 (tested). Multipart is off. `LocalRequestFilter` is `HIGHEST_PRECEDENCE`. It sets CSP (`default-src 'self'; frame-ancestors 'none'`), nosniff and, on `/api/`, `Cache-Control: no-store` on every response, including rejections. Host is checked against an allow-list plus the real local port. Hosts with a trailing dot, a suffix or an IPv6 form are rejected. Port parsing is strict. Origin is checked on non-safe methods only. `null`, foreign, wrong-port, wrong-scheme and multi-valued Origin are rejected. The rejection body does not echo the hostile value (tested). The UI uses only `textContent`, with no `innerHTML`, inline script or inline style. A stored-XSS test runs in 4 browsers. SQL is parameterised only. |
| Error handling | Pass. `GlobalExceptionHandler` extends `ResponseEntityExceptionHandler` and maps everything to one `ApiError` shape. 415 is deliberately reported as 400 (AD-05), 405 keeps its `Allow` header, and unreadable bodies get a generic message. The 500 handler logs the exception and returns a generic body, so no stack trace or SQL text leaks (tested). The UI handles network failure, 404 and 400 field errors. |
| Test coverage | Pass, see section 4. |
| Clarity | Good. The classes are small and the layering is clean. `PackageStructureTest` enforces it by scanning imports. |
| DRY | Good. The only real duplication is the HTTP helper code in `PerformanceTest`, `NotesApiIntegrationTest` and `BrowserTestSupport` (F-05). |
| Dependency safety | Pass, see section 5. |

## 4. Test-quality assessment

- **Real assertions.** The tests assert behaviour, not just status codes. Examples: the exact three-field JSON, the untrimmed round trip, nothing stored after invalid input, the unchanged stored note after an invalid PUT, and an id in the body being ignored. `StrictJsonTest` pins the Jackson coercion behaviour (numbers, booleans, arrays and objects are rejected as text).
- **Deterministic.** There are no sleeps. The Playwright tests use web-first assertions, unique titles and per-test cleanup through the API. The only time-based test is `PerformanceTest`, and it has about 250 times of headroom (8 ms measured against a 2000 ms limit). It is low risk, see F-04.
- **Isolation.** `src/test/resources/application.properties` shadows the main properties with `jdbc:h2:mem:${random.uuid}`. `TestIsolationTest` asserts that both the configured URL and the live connection are in-memory, and that `./data/notes-v2.mv.db` is unchanged. `PersistenceRestartTest` and `PerformanceTest` use `@TempDir`. I confirmed that `./data` is unchanged after the run.
- **Browser tests are honest.** `BrowserSession.assertNoBrowserErrors` fails on console errors (which includes CSP violations), page errors and failed requests. Whitelisting of "Failed to load resource" is limited to explicit statuses (400, 404). S1 proves the empty state is hidden while the request is held and also on a 500. S6 asserts that a dismissed confirm sends zero DELETE requests. S9 asserts exactly one POST on a double click.
- **BrowserLaunchPolicy.** `BrowserMatrix.launchOrSkip` throws `IllegalStateException` for required browsers (chromium, firefox) and `TestAbortedException` for optional ones (msedge, chrome). `BrowserReport` prints a `BROWSER-REPORT skipped` line with the reason. `BrowserLaunchPolicyTest` proves the policy without a browser. One gap: the launch exception is caught as `Exception | LinkageError`. That is fine, but a missing Playwright driver surfaces in `@BeforeAll`, which fails loudly (the code comment says so).
- **Gaps, none blocking.**
  - There is no test that an unreachable server shows "Could not reach the server." in the UI (F-02).
  - There is no test for the non-404 failed-delete path (F-01).
  - The Host and Origin rules are tested well under MockMvc and over a real socket (`FilterRandomPortTest`). A hostile Host over a real socket is not tested, because the JDK `HttpClient` cannot send one. The test class documents this.

## 5. Dependency review

Inspected `pom.xml` and `mvn dependency:tree`.
- Only approved changes are present: parent `spring-boot-starter-parent` 4.2.0; starters `webmvc`, `validation`, `jdbc`, `webmvc-test` and `jdbc-test` (the last two test-scoped); `playwright` 1.65.1 (test scope); `spring-boot-maven-plugin`.
- `maven.compiler.release` is still 26. H2 2.5.252 (runtime) and Gson 2.15.0 are kept as before (not in the diff). `junit-jupiter` 5.14.4 is removed and JUnit 6.1.3 now comes from the Boot BOM, which is expected for Boot 4.2.0. The explicit compiler and surefire plugin versions were dropped, and the parent manages them.
- Gson is unused in main and test code (PackageStructureTest forbids it in main) and is flagged in the pom as a "Removal candidate" (F-05).
- No credentials or repositories were added to the pom. There is no evidence of a vulnerable dependency, but I did not scan (see section 1).

## 6. Findings

Severity classes: Blocking, Major, Minor. There are no Blocking and no Major findings.

### F-01 (Minor) Failed delete (non-404) still hides the detail panel and resets the edit form
- Location: `src/main/resources/static/app.js:168-186` (REQ-005, BR-005).
- On a 500 or a network failure, `deleteNote` shows the alert. It then still hides the detail panel if it shows the same note, and calls `resetForm()` if that note is being edited, discarding what the user typed. The note still exists, so the UI state is wrong.
- Fix: move the two state-reset blocks inside `if (result.ok || result.status === 404)`. Add a Playwright case (route-fulfilled 500 for DELETE) that checks the form values are kept.

### F-02 (Minor) No test for the UI's network-failure path
- Location: `app.js:73-78` (`status === 0`), `NotesUiBrowserTest` (REQ-008).
- The "Could not reach the server." branch is never exercised.
- Fix: add a case using `page.route("**/api/notes", Route::abort)` and assert the alert text.

### F-03 (Minor) Untracked `docs/codemie/analytics/*.json` in the working tree
- Location: `git status` shows `?? docs/codemie/`.
- These files are not part of the plan or the implementation. They look like tool output. They could end up in the PR through `git add .`.
- Fix: do not stage them. Add them to `.gitignore` or delete them. Check the contents for anything confidential before any commit (security rule: no employer information in personal GitHub).

### F-04 (Minor) Wall-clock assertion in PerformanceTest
- Location: `src/test/java/org/example/notes/PerformanceTest.java:66-67` (REQ-009).
- It asserts under 2000 ms. The measured values are 1 to 8 ms, so the risk is low. A very loaded CI box could still produce a GC or JIT outlier. The test also parses the id and counts rows with regex and `split`, which is fragile if the JSON format changes.
- Fix: optional. Parse with `JsonMapper`, and keep the generous limit as it is. No action is needed for this run.

### F-05 (Minor) Dead dependency and duplicated HTTP helpers
- Location: `pom.xml` (the Gson dependency); the `send`/`api`/`call` helpers in `PerformanceTest`, `NotesApiIntegrationTest` and `BrowserTestSupport`.
- Gson is unused and is a known, documented carry-over. The three copies of a tiny helper are acceptable at this size.
- Fix: remove Gson in a later approved change (dependency changes need approval). Optionally extract a shared test helper.

### F-06 (Minor, informational) CSP has no `form-action` or `base-uri`
- Location: `LocalRequestFilter.java:34`.
- `default-src 'self'` does not cover `form-action` or `base-uri`. The page has no injectable HTML (textContent only), so the practical risk is nil today. The CSP matches the approved architecture (section 18), so this is not a deviation.
- Fix: optional hardening, to be considered in a later change: add `base-uri 'none'; form-action 'self'`.

## 7. Scope, traceability and removal of old code

- The known deviations (`favicon.svg`, `JsonConfig.java`, `scripts/smoke-test.ps1`) are present and justified. `JsonConfig` is needed for BR-004, and `StrictJsonTest` covers it. `favicon.svg` avoids a 404 console error in the browser tests.
- I found no other unplanned production code. `docs/codemie/` (F-03) is the only unplanned untracked item.
- The old code is fully removed. `git status` shows `Main.java`, `config/`, the old `web/*` classes, `Database`, `PayloadHash`, the idempotency tests and the other classes as deleted. The new `Note`, `JdbcNoteRepository`, `NoteService` and `NoteRequest` replace the old ones. The old `./data/notebook.*` files are untouched, and the new DB path is `./data/notes-v2` (AD-07).
- `.env` and `.mcp.json` are not tracked or committed. `application.properties` holds no secrets.

## 8. Missing tests (summary)

- F-01: UI behaviour on a failed delete (500).
- F-02: UI behaviour when the server is unreachable.
- Optional: a real-socket hostile Host test (not possible with the JDK `HttpClient`; covered under MockMvc).

## 9. Security concerns

None blocking. See F-06 (informational) and F-03 (do not commit the analytics files).

## 10. Final recommendation

**approve-with-conditions.** Correctness, security, error handling and test evidence are satisfactory, and the executed results match the developer's claims. These conditions apply before Gate 3. Neither requires a second review iteration unless code changes.
1. Fix F-01 and add the F-01 and F-02 tests. If the developer prefers to defer them, record them as Known Limitations in the PR package. They do not affect any REQ acceptance criterion.
2. Do not stage `docs/codemie/` (F-03).

Next agent: verifier-release. If F-01 is fixed, the verifier should re-run `mvn -B clean test` (expected result above: 232 tests plus the new ones, 0 failures) so that the evidence in 08-verification.md reflects the final code.
