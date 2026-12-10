---
run_id: "20261210-140013"
stage: implementation
agent: developer
status: submitted-for-code-review
inputs:
  - docs/runs/20261210-140013/01-requirements.md
  - docs/runs/20261210-140013/03-architecture.md (iteration 3, section 18 authoritative)
  - docs/runs/20261210-140013/05-plan.md
  - docs/runs/20261210-140013/state.json (gate2 approved, direct by the user)
created: "2026-12-10"
---

# Implementation: Notes Application (Spring Boot new build)

Gate 2 was approved directly by the user (`state.json` approvals.gate2_note). All 21 tasks were implemented and verified by executed commands. Nothing was committed, pushed or opened as a PR; every change is in the working tree (the old-code deletion is an unstaged deletion, so the user can commit it separately).

Environment: JDK 26.0.2 (Oracle), Maven 3.10.2, Windows 11, Spring Boot 4.2.0 (Spring Framework 7.1.0, Tomcat 11.0.27, Hibernate Validator 9.1.6.Final, Jackson 3.1.8), JUnit Jupiter 6.1.3, Mockito 5.24.0, Byte Buddy 1.18.17, H2 2.5.252, Gson 2.15.0, surefire 3.6.1 (parent-managed), Playwright 1.65.1.

## 1. Task status

| Task | Status | Evidence (real command, exit code, counts) |
|---|---|---|
| TASK-001 Part A | done | scratch project in `%TEMP%\nb-spike` (outside the repo). `mvn -B clean test -Dtest=SpikeWebTest,SpikeJdbcTest`: exit 0, 3 tests, 0 failures. `mvn -B test -Dtest=SpikeCoercionTest`: exit 0, 1 test. See section 4 |
| TASK-001 Part B | done | same scratch project, `mvn -B test -Dtest=SpikePlaywrightTest`: exit 0, 3 tests (chromium 159.0.8154.6, firefox 159.0, msedge 158.0.4370.61), 61 s including the first-time browser download |
| TASK-002 delete old code | done | 47 tracked files under `src/` deleted (31 under main incl. 3 static files, 16 under test incl. helpers). `mvn -B -q clean compile` exit 0; `mvn -B clean test` exit 0, "No tests to run", BUILD SUCCESS. `git check-ignore -v data` -> `.gitignore:53:/data/`. `./data/notebook*` untouched (timestamps unchanged) |
| TASK-003 pom.xml | done | `mvn -B -q clean test-compile` exit 0; `mvn dependency:list` and `dependency:tree` exit 0 (section 5) |
| TASK-004 bootstrap, config, isolation guard | done | `TestIsolationTest` 2 tests, `ContextLoadsTest` 3 tests, all pass |
| TASK-005 persistence | done | `JdbcNoteRepositoryTest` 16 tests pass |
| TASK-006 service | done | `NoteServiceTest` 12 tests pass (hand-written `FakeNoteRepository`, no Mockito) |
| TASK-007 validation (AD-17) | done | `NoteRequestValidationTest` 38 tests pass |
| TASK-008 REST controller | done | `NoteControllerTest` 17 tests pass |
| TASK-009 ApiError and handler | done | `GlobalExceptionHandlerTest` 17 tests pass |
| TASK-010 strict JSON scalars | done | `StrictJsonTest` 10 tests pass; needed a customizer (section 4) |
| TASK-011 LocalRequestFilter | done | `LocalRequestFilterTest` 28 tests, `FilterRandomPortTest` 2 tests pass |
| TASK-012 web UI | done | `StaticUiGuardTest` 10 tests (guards); behaviour evidenced by TASK-017 |
| TASK-013 API integration tests | done | `NotesApiIntegrationTest` 15 tests pass |
| TASK-014 restart test | done | `PersistenceRestartTest` 3 tests pass |
| TASK-015 timing test | done | `PerformanceTest` 1 test pass; timings below |
| TASK-016 browser infrastructure | done | `BrowserLaunchTest` 4 tests (one per browser), `BrowserLaunchPolicyTest` 4 tests pass |
| TASK-017 scenarios S1 to S9 | done | `NotesUiBrowserTest` 44 tests (11 methods x 4 browsers) pass |
| TASK-018 smoke test | done | `powershell -NoProfile -File scripts/smoke-test.ps1`: exit 0, 24 checks, 0 failed, 20 s |
| TASK-019 modularity guard | done | `PackageStructureTest` 6 tests pass |
| TASK-020 docs and changelog | done | `README.md` rewritten, `CHANGELOG.md` extended; no other docs changed by me |
| TASK-021 final verification | done | section 3 |

No task is blocked. No retry of a failing test was needed (the only failures seen were during development and were fixed, section 6).

## 2. Files

New and changed under the repository (working tree, uncommitted):

Changed: `pom.xml`, `README.md`, `CHANGELOG.md`.

Deleted (TASK-002): the whole old `src/main/java`, `src/main/resources/static/{index.html,app.js,style.css}` content and `src/test/java` (47 files, listed in the plan section 12.3). Several new files reuse an old path (`NotesApplication.java`, `model/Note.java`, `persistence/NoteRepository.java`, `persistence/JdbcNoteRepository.java`, `service/NoteService.java`, `web/NoteRequest.java`, three static files, some tests), so `git status` shows them as modified.

Main sources (`src/main/java/org/example/notes`): `NotesApplication`, `model/Note`, `persistence/{NoteRepository,JdbcNoteRepository}`, `service/{NoteService,NoteNotFoundException}`, `validation/{NonBlankText,NonBlankTextValidator}`, `web/{NoteController,NoteRequest,ApiError,GlobalExceptionHandler,LocalRequestFilter,JsonConfig}`.
Resources: `application.properties`, `schema.sql`, `static/{index.html,app.js,style.css,favicon.svg}`.
Test resources: `src/test/resources/application.properties`.
Tests (`src/test/java/org/example/notes`): `TestIsolationTest`, `ContextLoadsTest`, `NotesApiIntegrationTest`, `PersistenceRestartTest`, `PerformanceTest`, `StaticUiGuardTest`, `PackageStructureTest`, `persistence/JdbcNoteRepositoryTest`, `service/{FakeNoteRepository,NoteServiceTest}`, `web/{LocalMockMvcConfig,NoteRequestValidationTest,NoteControllerTest,GlobalExceptionHandlerTest,StrictJsonTest,LocalRequestFilterTest,FilterRandomPortTest}`, `browser/{BrowserSpec,BrowserMatrix,BrowserReport,BrowserSession,BrowserTestSupport,BrowserLaunchTest,BrowserLaunchPolicyTest,NotesUiBrowserTest}`.
Script: `scripts/smoke-test.ps1`.

Untouched on purpose: `.env`, `.mcp.json`, `./data/notebook*`, earlier run directories, the root `requirements.md`, `architecture.md`, `design-review.md`, `impl-plan.md` (already modified by earlier stages; not edited by me), `.claude/`.

## 3. Final verification (TASK-021), real output

All commands from the project root.

| Command | Exit | Result |
|---|---|---|
| `mvn -B clean test` | 0 | Tests run: 232, Failures: 0, Errors: 0, Skipped: 0. BUILD SUCCESS (43 s) |
| `mvn -B test -DexcludedGroups=browser` | 0 | Tests run: 184, Failures: 0, Errors: 0, Skipped: 0 |
| `mvn -B test -Dgroups=browser` | 0 | Tests run: 48, Failures: 0, Errors: 0, Skipped: 0 |
| `mvn -B dependency:list` / `dependency:tree` | 0 / 0 | effective versions in section 5 |
| `powershell -NoProfile -File scripts/smoke-test.ps1` | 0 | 24 checks, 0 failed |

184 + 48 = 232. Of the 232, 184 are non-browser tests (this includes the 4 `BrowserLaunchPolicyTest` tests, which need no browser and are untagged) and 48 are tagged `browser`.

Per class (from the full run): BrowserLaunchPolicyTest 4, BrowserLaunchTest 4, NotesUiBrowserTest 44, ContextLoadsTest 3, NotesApiIntegrationTest 15, PackageStructureTest 6, PerformanceTest 1, JdbcNoteRepositoryTest 16, PersistenceRestartTest 3, NoteServiceTest 12, StaticUiGuardTest 10, TestIsolationTest 2, FilterRandomPortTest 2, GlobalExceptionHandlerTest 17, LocalRequestFilterTest 28, NoteControllerTest 17, NoteRequestValidationTest 38, StrictJsonTest 10.

### Browsers (REQ-013 reporting rule)

Printed by the tests (`BROWSER-REPORT` lines):

| Browser | Required | Result | Version |
|---|---|---|---|
| chromium (Playwright build) | yes | run, 12 tests passed | 159.0.8154.6 |
| firefox (Playwright build) | yes | run, 12 tests passed | 159.0 |
| msedge channel (installed Microsoft Edge) | no | run, 12 tests passed | 158.0.4370.61 |
| chrome channel (installed Google Chrome) | no | run, 12 tests passed | 158.0.8127.108 |

Playwright for Java 1.65.1. Skipped browsers in the final run: none (Edge and Chrome were installed). Each browser ran `BrowserLaunchTest` (1) plus 11 scenario methods. Chromium and Firefox are Playwright builds, not the branded latest stable Chrome and Firefox. Playwright downloaded its browsers from its CDN on first use (the cache `%LOCALAPPDATA%\ms-playwright` now also holds `chromium-1255`, `firefox-1572`, `webkit-2388`, `chromium_headless_shell-1255`, `ffmpeg-1013`; `Playwright.create()` installs the default set, WebKit included, although no test uses WebKit). Download size and duration were not measured separately: the first Part B spike run took 61 s in total. No network failure occurred, so no retry was needed.

Scenario coverage per browser: S1 empty state (while loading held by a route, after a successful empty list, not on a 500), S2 create, S3 invalid input (whitespace title, blank description, 101 and 1001 characters; alert names the field; typed values kept; nothing stored), S4 view, S5 edit, S6 delete (dismiss: dialog text `confirm:Delete this note?`, DELETE counter 0, note still on the server; accept: counter 1, note gone, empty state back), S7 note deleted elsewhere (404 message, list refreshed), S8 no console error, page error or failed request on the happy path (a CSP violation would show as a console error), S9 double click on Save creates one note (POST counter 1, one note), plus an HTML-looking title shown as text.

Mutation check (not part of the suite, done once by hand): `app.js` was temporarily changed so the confirm result was ignored; the four S6-dismiss tests failed (`expected: 0L`); the file was restored (confirmed by grep).

### Timing (REQ-009), file DB in a temp dir, 1000 seeded notes, limit 2000 ms

First `PerformanceTest` run: create 8 ms, list (1001 items) 7 ms, view 3 ms, update 4 ms, delete 3 ms. Full-suite run: create 7, list 6, view 3, update 10, delete 2. All far below 2000 ms.

### Smoke test log (24 checks, all PASS)

mvn clean package exit 0; jar exists; `java -jar` starts; POST 201; GET list contains note; GET / 200 with the page and a Content-Security-Policy header; invalid POST 400; unknown path 404; server answers afterwards; restart on the same database keeps the note; start on an occupied port exits non-zero with "already in use"; `mvn spring-boot:run` starts, sees the note written by the jar run, and passes the same API checks. The script stopped only its own PIDs (17644, 30008, 26100, 30472 and their children; all gone afterwards) and removed its temp directory. `./data` was not touched.

## 4. TASK-001 spike findings

Scratch project outside the repo, real package names (`org.example.notes...`), the final pom, JDK 26.0.2.

- `@WebMvcTest` with `@MockitoBean` (Boot 4 packages `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, `org.springframework.test.context.bean.override.mockito.MockitoBean`): works. Mockito is usable; JDK 26 prints "Mockito is currently self-attaching ... will no longer work in future releases of the JDK" and "A Java agent has been loaded dynamically" (warnings only). The no-Mockito fallback and a surefire `argLine` were therefore not needed (D7 `argLine` not raised). Service tests still use a hand-written fake; web slices use `@MockitoBean`.
- `@JdbcTest` with `JdbcClient` on H2 2.5.252: works (`org.springframework.boot.jdbc.test.autoconfigure.JdbcTest`).
- A `Filter` bean (`LocalRequestFilter`, `@Component`) IS picked up by `@WebMvcTest`; no fallback to `@SpringBootTest` was needed. A `@Configuration` class (`JsonConfig`) is not picked up by the slice and must be imported or the test must be a `@SpringBootTest` (`StrictJsonTest` is).
- Confirmed `ResponseEntityExceptionHandler` override signatures on Spring Framework 7.1 (all `protected ResponseEntity<Object>`, parameters `(<Exception>, HttpHeaders, HttpStatusCode, WebRequest)` except the first): `handleExceptionInternal(Exception, Object body, HttpHeaders, HttpStatusCode, WebRequest)`, `handleMethodArgumentNotValid`, `handleHttpMediaTypeNotSupported`, `handleHttpMessageNotReadable`, `handleHandlerMethodValidationException(HandlerMethodValidationException, ...)`. Observed: 405, 404 (also for `/unknown.png`), 406, 415 -> 400 without an `Accept` header, malformed and empty body -> 400 with the generic message, NBSP title -> 400 naming `title`, non-numeric and out-of-range id -> 400, RuntimeException -> 500 with a generic body. `TypeMismatchException` is handled by the base class through `handleExceptionInternal` (message "Bad request").
- Jackson 3 scalar coercion: the default accepts `{"title":123}` and `{"title":true}` as strings (observed 201), arrays and objects are rejected. The Boot property `spring.jackson.mapper.allow-coercion-of-scalars=false` had no effect on String targets. A `JsonMapperBuilderCustomizer` that sets `CoercionAction.Fail` for `LogicalType.Textual` with `CoercionInputShape.Integer`, `Float` and `Boolean` rejects them (400). This is `web/JsonConfig` (TASK-010).
- First 406 observation (200 with empty body) was an artefact of a mocked service returning null; re-run with a real return value gave 406 in the `ApiError` shape (covered by `GlobalExceptionHandlerTest`).
- Playwright 1.65.1 on JDK 26.0.2: Chromium, Firefox and the `msedge` channel launch headless against a `RANDOM_PORT` Spring test (versions above). `1.65.2` was not needed.
- `dependency:tree`: Gson 2.15.0 is the only Gson (compile); one SLF4J API 2.0.20 with Logback 1.6.6 only (no `slf4j-simple`); Playwright brings `jspecify`, `driver` and `driver-bundle`. No exclusion required.
- Explicit compiler 3.15.0 and surefire 3.5.4: dropped in favour of the parent-managed versions (surefire 3.6.1), D2 default. `-Dgroups` and `-DexcludedGroups` work with JUnit 6 on this surefire (section 3).

## 5. TASK-003 effective versions (from `mvn dependency:list`)

spring-boot 4.2.0, spring-core and spring-webmvc 7.1.0, tomcat-embed-core 11.0.27, hibernate-validator 9.1.6.Final, jackson-databind (tools.jackson) 3.1.8, logback-classic 1.6.6, slf4j-api 2.0.20, h2 2.5.252 (runtime), gson 2.15.0, junit-jupiter 6.1.3 (test), mockito-core 5.24.0, byte-buddy 1.18.17, playwright 1.65.1 (test). No `junit-jupiter` 5.14.4, no Spring Security, no actuator, no JPA.

`git diff pom.xml`: parent added; starters webmvc, validation, jdbc; test starters webmvc-test and jdbc-test; Playwright 1.65.1 (test); H2 2.5.252 runtime and Gson 2.15.0 kept (with a comment that Gson is unused); `spring-boot-maven-plugin` declared; `junit-jupiter` 5.14.4, explicit compiler and surefire plugins removed; `maven.compiler.release` 26 and `project.build.sourceEncoding` kept.

## 6. Deviations, findings and things to know

1. Spike scope. TASK-001 Part A and B ran in the scratch project; the spike classes (handler, filter, request, validator) became the first draft of the real classes. TASK-016 re-ran the launch check inside the repo.
2. Strict JSON (TASK-010) needed a customizer (`web/JsonConfig`) because Jackson 3 coerces numbers and booleans to String by default. This is the planned fallback, no new dependency.
3. New file not in the plan: `static/favicon.svg` and a `<link rel="icon">` in `index.html`. Edge and Chrome request `/favicon.ico`; the 404 JSON response appeared as a console error ("Failed to load resource ... 404") and failed `BrowserLaunchTest` in those two browsers. The icon is a small SVG with no external URL.
4. Playwright `fill()` honours `maxlength` (typed text is truncated at 100), so the first S3 run created a valid 100-character note instead of showing the over-length message. S3 now sets the value through `evaluate` for the 101 and 1001 character cases, and asserts the `maxlength` attributes. This is a test correction, not an app change.
5. `LocalMockMvcConfig` (test helper, not in the plan) gives MockMvc a Host header and local port for tests that are not about the filter. `LocalRequestFilterTest` does not import it and sets Host and port explicitly.
6. `SpringApplicationBuilder.properties(...)` sets lowest-precedence defaults, which the test `application.properties` would override; `PersistenceRestartTest` and `PerformanceTest` therefore pass `--spring.datasource.url=...` and `--server.port=0` as command-line arguments (highest precedence). Neither test touches `./data` (the `data/` directory listing is unchanged after the full run).
7. `JdbcNoteRepositoryTest.schemaScriptCanRunAgainWithoutError` runs outside the test transaction (DDL commits) and deletes its own row; before that fix it left a row that broke another test.
8. Unit validation tests live in `web/NoteRequestValidationTest` (the plan proposed the name only).
9. Error messages: `TypeMismatchException` and framework 400/404/405/406 responses use fixed generic messages ("Bad request", "Resource not found", "Method not allowed", "Not acceptable"); the invalid parameter name is not echoed.
10. Optional-browser skip behaviour could not be shown end to end because Edge and Chrome are installed here. It is covered at unit level by `BrowserLaunchPolicyTest` (required launch failure throws `IllegalStateException`, never a skip; optional failure throws `TestAbortedException`). The check "remove the browser cache and see the required browsers fail" from the plan was NOT run; the unit-level rule test is the alternative named in the plan.
11. The description limit is 1000 characters (requirement), the earlier build used 2000; README and CHANGELOG say so.
12. Old coverage that no longer exists by design: idempotency, timestamps, request-size cap, conflict and busy handling (AD-01, BR-008).
13. REQ-008 and REQ-011 are reported as reviewed, not tested: `StaticUiGuardTest` and `PackageStructureTest` are guards only.
14. The TASK-018 script failed on its first run (a GET carried a null body parameter converted to an empty string: "Cannot send a content-body with this verb-type"); fixed and re-run, the passing run is the one reported.
15. `git status` shows the working tree as `M`/`??`; nothing is staged (the deletion was unstaged after `git rm`). The user decides commits at Gate 3, and the plan suggests the deletion, the pom and the feature work as separate commits.
16. State of `state.json`: only `stage_status` and `next_action` updated (approvals untouched).

## 7. Requirement and business-rule traceability

| ID | Implemented in | Evidence (executed) |
|---|---|---|
| REQ-001 create | `NoteController.create`, `NoteService.create`, `JdbcNoteRepository.insert` | JdbcNoteRepositoryTest, NoteServiceTest, NoteControllerTest, NotesApiIntegrationTest, UI S2 |
| REQ-002 list | `NoteController.list`, `findAll` (id desc) | list tests, `[]` test, UI S1/S2 |
| REQ-003 view | `NoteController.get`, UI detail panel | NoteControllerTest, integration, UI S4 |
| REQ-004 update | `NoteController.update` | service/controller/integration tests incl. 404 and unchanged-on-invalid, UI S5 |
| REQ-005 delete | `NoteController.delete`, `confirm` in `app.js` | tests incl. 404, UI S6 dismiss and accept |
| REQ-006 validation | `NoteRequest`, `NonBlankText`, `GlobalExceptionHandler`, `JsonConfig` | NoteRequestValidationTest, GlobalExceptionHandlerTest, StrictJsonTest, integration, UI S3 |
| REQ-007 persistence | H2 file `./data/notes-v2`, `schema.sql` | JdbcNoteRepositoryTest, PersistenceRestartTest, smoke restart check |
| REQ-008 simple, no framework UI | static HTML/CSS/JS | reviewed; StaticUiGuardTest (guard) |
| REQ-009 under 2 s | simple SQL, unpaged list by design | PerformanceTest (timings above) |
| REQ-010 stays up after errors | `GlobalExceptionHandler` | handler recovery test, integration recovery test, smoke test |
| REQ-011 modular | layered packages | reviewed; PackageStructureTest (guard) |
| REQ-012 changes only on explicit action | no side effects on GET or failed requests | integration test, UI S6 |
| REQ-013 modern browsers | tested on 4 browsers | BrowserLaunchTest, NotesUiBrowserTest |
| BR-001 missing field | `NonBlankText` (null fails) | validation, handler, integration, UI |
| BR-002 blank/whitespace | `NonBlankText` (NBSP, U+2003, U+3000, tab, newline) + DB CHECK backstop | same plus repository CHECK test |
| BR-003 100 / 1000 limits | `@Size` (UTF-16) | 100/101 and 1000/1001 boundaries, trailing space, emoji counts as 2 |
| BR-004 error message names the field | `ApiError.fieldErrors` | handler tests, UI S3 |
| BR-005 empty-state message | `#empty-state` | `[]` API test, UI S1 |
| BR-006 delete confirmation | `window.confirm("Delete this note?")` | UI S6 dialog text and request counters |
| BR-007 not found = 404 | `NoteNotFoundException` | service, controller, handler, integration, UI S7 |
| BR-008 only id/title/description | `Note` record, three-column table | three-column test, JSON shape test |
| CON-001 local only | `server.address=127.0.0.1`, `LocalRequestFilter` | ContextLoadsTest, LocalRequestFilterTest, FilterRandomPortTest |
| CON-002 no auth | no security starter | `dependency:list` |
| CON-003/004 | multipart disabled, no such endpoints | ContextLoadsTest, 404/405 tests |
| CON-006 simple run | README, `spring-boot:run`, jar | smoke test |
| CON-007/008 Java 26 with Boot | `maven.compiler.release` 26 | whole suite and smoke on JDK 26.0.2 |
| AD-16 | `LocalRequestFilter`, no inline JS | filter tests, StaticUiGuardTest, UI S8 |
| AD-17 | `NonBlankText`, `@Size`, untrimmed storage | NoteRequestValidationTest, repository untrimmed test |

## 8. Known limitations and open items

- Spring Boot 4.2.0 on JDK 26 is not officially confirmed by the Spring project (R-01); verified here on JDK 26.0.2 only. Mockito's dynamic agent warning is a forward risk for a later JDK (would need a surefire `argLine`, which needs approval).
- Browser runs used Playwright's Chromium 159 and Firefox 159 plus installed Edge 158 and Chrome 158; other versions, WebKit/Safari and non-Windows platforms were not tested.
- The list is unpaged by design; the timing test covers 1000 notes only.
- Old notes in `./data/notebook` are not shown by this version (user decision, no migration).
- Gson stays declared and unused.
- The design review was not re-run on architecture iteration 3 (plan risk P-01).
- Code review (stage 6) and verification report (stage 7) are not done here.

## 9. Remaining tasks

None of TASK-001..021. Next stage: `code-reviewer`, then verification and PR package, then Gate 3 before any commit, push or PR.

## 10. Code review iteration 1 fixes

Review `07-code-review.md`: approved with conditions, 0 Blocking, 0 Major, 6 Minor. Changes made (no commit, no staging, no new dependency, `docs/codemie/` untouched):

- F-01: in `static/app.js` `deleteNote`, hiding the detail panel and resetting the edit form now happen only inside `if (result.ok || result.status === 404)`; a failed delete (500 or network error) shows the alert and keeps the detail panel, the edit form and the listed note.
- F-02 and the F-01 test: two new parameterised tests in `NotesUiBrowserTest` (`failedDeleteWithServerErrorKeepsDetailPanelAndEditForm`, `failedDeleteWithNetworkErrorShowsCouldNotReachTheServer`; 4 browsers each, 8 invocations). They route the DELETE to a 500 response or abort it, then assert the alert text ("Internal server error" / "Could not reach the server."), detail panel visible, form still "Edit note" with the values, note still listed and still on the server (GET 200).
- Mutation check by hand: with the old unconditional reset restored, `mvn -B test -Dtest='NotesUiBrowserTest#failedDelete*'` gave 8 tests, 8 failures; with the fix, 8 tests, 0 failures.
- F-04, F-05, F-06: no change. F-03: `docs/codemie/` is pre-existing and untracked; not touched.

Results after the fix:
- `mvn -B clean test`: exit 0, Tests run: 240, Failures: 0, Errors: 0, Skipped: 0 (previously 232; +8). Browsers run: chromium 159.0.8154.6, firefox 159.0, msedge 158.0.4370.61, chrome 158.0.8127.108, none skipped.
- `powershell -NoProfile -File scripts/smoke-test.ps1`: exit 0, 24 checks, 0 failed.
