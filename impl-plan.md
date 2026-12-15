---
run_id: "20261210-140013"
stage: implementation-planning
agent: implementation-planner
status: submitted
replaces: "impl-plan.md of run 20261201-133702 (no-code-change verification plan, committed in 18b82e9; still in git history and docs/runs/20261201-133702/05-plan.md)"
source: docs/runs/20261210-140013/05-plan.md
iteration: 1
created: "2026-12-10"
---


# Implementation Plan: Notes Application (Spring Boot new build)

Status: submitted for Gate 2 human review. NOT approved. No code, `pom.xml` or test was changed or run while writing this plan. Implementation does not start until the user gives explicit Gate 2 approval.

Preconditions checked:
- Gate 1: `state.json` approvals.gate1 = approved (user, direct, 2026-12-10); `01-requirements.md` status approved.
- Design review: iteration 2 of 3, verdict approve-with-conditions, 0 Blocking. The architect then issued Addendum 1 and Addendum 2 (architecture iteration 3), which respond to the conditions. The review itself was not re-run on iteration 3 (the review said no third iteration is needed if conditions in its 10.7 are carried into the plan; this plan carries them).
- Architecture: iteration 3, submitted, not approved; acceptance is part of Gate 2. Addendum 2 (section 18) wins over everything earlier.

Supersedes: the plan of run 20261201-133702 (a no-code-change verification plan, committed in 18b82e9 and still in git history and `docs/runs/20261201-133702/05-plan.md`). The root `impl-plan.md` is replaced by this plan.

## 0. Resolution table for stale items (design review condition 1, 10.7 item 1)

`03-architecture.md` still contains older text that the addenda correct. The plan uses the "Authoritative reading" column. Developers must not copy from the stale locations.

| # | Stale item (where) | Authoritative reading used by this plan | Source |
|---|---|---|---|
| 1 | Sections 12.1 and 12.2 (history of Boot 3.5.16 and `junit-bom`) | Boot 4.2.0 parent proposal in A1.2 plus Playwright; no `junit-bom` block | A1.1, A1.2, 18.8 #1 |
| 2 | Section 16 old decision list | Open decisions are exactly the eight items in 18.10 (section 8 below) | 18.10 |
| 3 | Section 11 Performance row (in-memory, single call) | File DB in `@TempDir`, ~1000 notes, 2000 ms per operation | A1.7 F-12, TASK-015 |
| 4 | Section 11 "Static UI" row, R-13, A1.12 old text, A1.11 decision 8 | Playwright browser tests are the BR-005/BR-006/REQ-013 evidence; static assertions are guards only; R-15 replaces R-13 | 18.3, A1.12 |
| 5 | A1.12 "`controller` does not touch `persistence`" | Package guard: `web` does not touch `persistence`; there is no `controller` package | 18.8 #5, TASK-019 |
| 6 | `@NotBlank` in sections 5, 7.2, 15 | Custom Unicode-aware non-blank constraint `NonBlankText` (AD-17, pending decision D6; fallback `@NotBlank` if D6 declined) | AD-17, TASK-007 |
| 7 | `NoteNotFoundException` "service (or model)" | Package `org.example.notes.service` | A1.8, 18.8 #7 |
| 8 | 12.3 and R-03 "deletion needs Gate 2 approval" | Deletion approved by the user (decision 2); still its own task and commit | 18.1, TASK-002 |
| 9 | AD-08 Boot 3 property name for Gson mapper | Not offered; Jackson 3 stays the mapper; Gson kept unused (D4) | 18.8 #9 |
| 10 | Section 9 claim that Spring sets `nosniff` by default | Claim ignored; `LocalRequestFilter` sets the header | 18.8 #10, TASK-011 |
| 11 | `ErrorResponse` record name anywhere | `ApiError` (avoids clash with `org.springframework.web.ErrorResponse`) | 18.5 |
| 12 | A1.3 guard "no new `data/notes-v2*` file" | Withdrawn; guard asserts datasource URL is `jdbc:h2:mem:` and not `notes-v2` or `./data`; secondary check compares existence plus last-modified of `data/notes-v2.mv.db`, passes if unchanged | 18.6, TASK-004 |
| 13 | A1.4 filter bullet (Host `<port>`, Origin) | Full rules in 18.4 (missing Host, port from `request.getLocalPort()`, case, IPv6, `Origin: null`, filter writes its own `ApiError`) | 18.4, TASK-011 |
| 14 | A1.5 "TASK-001 after the pom is approved" | TASK-001 Part A runs on a scratch copy outside the repo (no repo `pom.xml` change); Part B (Playwright) is blocked until Gate 2, per condition 4 | 10.7 items 3-4 |
| 15 | A1.7 F-08 suggests `String.strip()` for blank | `strip()` also excludes NBSP, so it is insufficient; TASK-007 uses `Character.isWhitespace(cp) \|\| Character.isSpaceChar(cp)` for every code point and tests NBSP, tab, newline, U+2003, U+3000 | A1.1 (observed NBSP), TASK-007 |
| 16 | `01-requirements.md` / `state.json` old CON-007/CON-008 wording and `design_review: 0` | `01-requirements.md` already carries the dated notes. `state.json` is orchestrator bookkeeping and is not edited by the planner; the user decisions are cited from architecture 18.1 | 18.9 |

## 1. Implementation overview

Replace the JDK `HttpServer` implementation with a Spring Boot 4.2.0 layered application (Controller -> Service -> Repository, `JdbcClient`, H2 file DB `./data/notes-v2`, Bean Validation, one `ApiError` JSON shape, static HTML/CSS/JS UI). Everything is verified by automated tests: JUnit 6 unit, slice and integration tests, a file-DB restart and timing test, Playwright browser tests (Chromium and Firefox required; `msedge` and `chrome` channels optional) and a scripted packaging smoke test. There are no manual tests (user decision 3).

Observed repository state (read-only inspection):
- `pom.xml`: no parent; `maven.compiler.release` 26; H2 2.5.252 (runtime); Gson 2.15.0; `junit-jupiter` 5.14.4 (test); explicit compiler 3.15.0 and surefire 3.5.4. All of this is changed only by TASK-003 after Gate 2.
- `src/main`: old JDK-server code in `org.example` (`Main`) and `org.example.notes.{config,model,persistence,service,validation,web}` plus `static/{index,app,style}`. `src/test`: 17 test classes for that code (JUnit 5). No reuse is planned (AD-01); old code stays in git history (2b63583) and the prior run artifacts.
- `.gitignore` already contains `/data/`, `*.mv.db`, `*.trace.db`, `target/`, `.env`, `.mcp.json`. A `data/` directory exists locally and is left untouched (D3).
- Root `CHANGELOG.md` and `README.md` exist and are updated by TASK-020. No `scripts/` directory exists (TASK-018 proposes one small script, see risk P-05).

Rules for every task: the developer implements only approved tasks; no dependency, Java release or structure change beyond what TASK-003 lists; tests deterministic (no sleeps, in-memory H2 with unique names, `@TempDir` for file DBs, never the relative `./data`); never claim a test passed unless executed; record command, exit code and counts; do not push.

## 2. Task breakdown

Legend. Priority: P0 critical, P1 high, P2 medium, P3 low. Complexity: S small, M medium, L large. "Blocked" lists the Gate 2 decision (D1 to D8, section 8) that must be approved first, on top of general Gate 2 approval. Test class names are proposals under `src/test/java/org/example/notes/` and may be adjusted by the developer without scope change.

### TASK-001 - Stack spike on the real pom (scratch copy)
- Priority P0, Complexity M.
- Description: Verify the proposed stack on JDK 26 before any feature code, in a scratch directory outside the repository (copy of the real `pom.xml` edited to the A1.2 proposal plus the real package names and a minimal controller, request record, advice, filter). Part A (not blocked): `@WebMvcTest` with `@MockitoBean`; `@JdbcTest`/plain `DataSource` with `JdbcClient` on H2 2.5.252; Bean Validation on a request record including NBSP behaviour; `@PathVariable("id")`; `GlobalExceptionHandler extends ResponseEntityExceptionHandler` with the exact override signatures on Spring Framework 7.1 (`handleExceptionInternal`, `handleHttpMediaTypeNotSupported`, `handleMethodArgumentNotValid`, `HandlerMethodValidationException` handler, `NoResourceFoundException`) giving 405, 404, 406 and 415-to-400; Jackson 3 scalar coercion for `{"title":123}` and the Boot customizer to disable it; whether a `@WebMvcTest` slice picks up a `Filter` bean; `mvn dependency:list` and `mvn dependency:tree` (Gson 2.15.0 wins; one SLF4J binding; effective Spring, Tomcat, Hibernate Validator, JUnit, Mockito, Byte Buddy versions); explicit-compiler/surefire versus parent-managed versions (decide keep or drop, D2). Part B (blocked on Gate 2, D2 and D8): add Playwright 1.65.1 (try 1.65.2 if 1.65.1 fails), download browsers, launch headless Chromium, Firefox and `msedge` channel against a `RANDOM_PORT` Spring test, one assertion each, record `browser.version()`; confirm no `slf4j-simple` clash (add exclusion proposal if needed).
- No-Mockito fallback (A1.5): if Mockito or Byte Buddy fails on JDK 26, use hand-written fakes (`FakeNoteRepository`, stubbed service via `@TestConfiguration`); if a dynamic-agent error appears, propose a surefire `argLine` for approval (D7); if `@WebMvcTest` fails, use `@SpringBootTest` + MockMvc. The spike outcome sets which style TASKs 006, 008, 009 use.
- Traceability: CON-007, CON-008, REQ-010, REQ-006, BR-001..004, REQ-013; AD-02, AD-05, AD-14, AD-17, A1.5, R-01, R-11, R-14, R-15, R-17.
- Files: scratch directory only (outside the repo). Output recorded in `06-implementation.md` (command, exit code, counts, versions). No repo file is changed.
- Tests: the spike tests themselves (about 10 throwaway tests, automated).
- Acceptance/verification: `mvn -q clean test` in the scratch project exits 0 with all spike tests run (counts recorded, none skipped except channel browsers with reason); `mvn dependency:tree` output saved; written list of confirmed override signatures and the Jackson 3 coercion result.
- Dependencies: none (Part A). Part B: Gate 2 approval of D2 and D8.
- Blocked: Part A no. Part B yes (D2, D8). TASK-001 is closed only when both parts are recorded; later tasks may start after Part A except the browser tasks (TASK-016, TASK-017).

### TASK-002 - Remove the old implementation, tests and UI (own commit)
- Priority P1, Complexity S.
- Description: Delete everything listed in architecture 12.3: `org/example/Main.java`; `org/example/notes/{NotesApplication,config/*,model/*,persistence/*,service/NoteService,validation/*,web/*}`; all 17 files under `src/test/java`; `static/{index.html,app.js,style.css}` (rewritten later). One commit containing only deletions, so it is reviewable and revertible. Confirm `/data/` is git-ignored (observed yes) and do not touch `./data/notebook`. Because the old tests use JUnit 5 and the pom is still unchanged at this point, the deletion commit leaves an empty but compiling project.
- Traceability: AD-01, R-03, F-07, BR-008, user decision 2.
- Files: `src/main/java/**`, `src/test/java/**`, `src/main/resources/static/*` (deleted).
- Tests: none (deletion). Check that nothing from the old suite remains referenced.
- Acceptance: `git status` shows only deletions; `mvn -q clean compile` and `mvn -q clean test` exit 0 with "No tests to run" (output recorded); `git check-ignore data` confirms ignored.
- Dependencies: Gate 2 approval; TASK-001 Part A recommended first (so the deletion is not done if the stack is rejected).
- Blocked: no decision pending (user-approved).

### TASK-003 - `pom.xml` change (Boot 4.2.0 parent, starters, Playwright)
- Priority P0, Complexity M.
- Description: Apply exactly the approved A1.2 proposal plus Playwright. Add parent `org.springframework.boot:spring-boot-starter-parent:4.2.0` with empty `<relativePath/>`; keep `maven.compiler.release` 26 and `project.build.sourceEncoding`; add `spring-boot-starter-webmvc`, `spring-boot-starter-validation`, `spring-boot-starter-jdbc`; test scope `spring-boot-starter-webmvc-test`, `spring-boot-starter-jdbc-test`; keep H2 2.5.252 (runtime) and Gson 2.15.0 explicit (D4); remove explicit `junit-jupiter` 5.14.4; declare `spring-boot-maven-plugin` in `<build><plugins>` so `repackage` binds; add `com.microsoft.playwright:playwright:1.65.1` (test) with any exclusion TASK-001 requires; keep or drop explicit compiler 3.15.0 and surefire 3.5.4 as TASK-001 decided. No other dependency, plugin or surefire configuration unless TASK-001 proves it necessary and the user approves it (D7).
- Traceability: CON-007 (relaxed), CON-008, AD-02, A1.2, 12.2, R-01, R-02, R-14; REQ-013 (Playwright).
- Files: `pom.xml` only.
- Tests: none new; build checks.
- Acceptance: `mvn -q clean test-compile` exit 0; `mvn dependency:list` and `mvn dependency:tree` show Spring Boot 4.2.0, Spring Framework 7.1.0, JUnit 6.1.3, Gson 2.15.0, H2 2.5.252, Playwright 1.65.1 and no `junit-jupiter` 5.14.4, outputs recorded; `git diff pom.xml` shown to the user as part of the diff review.
- Dependencies: TASK-001 (Part A), TASK-002, Gate 2.
- Blocked: YES. D1 (Boot 4.2.0 vs 4.1.3, JDK 26 unconfirmed), D2 (the pom change including Playwright version and compiler/surefire choice), D4 (Gson). Browser tasks stay blocked at least until this task is approved and done (condition 4).

### TASK-004 - Application bootstrap, configuration and test isolation guard
- Priority P0, Complexity S.
- Description: Create `org.example.notes.NotesApplication` (`@SpringBootApplication`). Create `src/main/resources/application.properties`: `server.address=127.0.0.1`, `server.port=8080`, `spring.datasource.url=jdbc:h2:file:./data/notes-v2`, `spring.sql.init.mode=always`, `spring.h2.console.enabled=false`, `server.error.whitelabel.enabled=false`, `spring.servlet.multipart.enabled=false`. Create `src/test/resources/application.properties` with `spring.datasource.url=jdbc:h2:mem:${random.uuid};DB_CLOSE_DELAY=-1`, `spring.sql.init.mode=always`, and repeat every main property tests need (A1.3). No JPA, security, actuator or template engine.
- Traceability: CON-001, CON-006, CON-008, REQ-007, AD-07, AD-10, AD-15, A1.3, 18.6, R-12.
- Files: `src/main/java/org/example/notes/NotesApplication.java`; `src/main/resources/application.properties`; `src/test/resources/application.properties`.
- Tests (automated): `TestIsolationTest` (`@SpringBootTest`): the `spring.datasource.url` property and `Connection.getMetaData().getURL()` start with `jdbc:h2:mem:` and contain neither `notes-v2` nor `./data`; secondary check that `data/notes-v2.mv.db` has the same existence and last-modified time before and after the class; `ContextLoadsTest` (context starts, H2 console path `/h2-console` returns 404, bound address property is `127.0.0.1`).
- Acceptance: `mvn -q test -Dtest=TestIsolationTest,ContextLoadsTest` exit 0, counts recorded.
- Dependencies: TASK-003.
- Blocked: indirectly by TASK-003 (D1, D2, D4).

### TASK-005 - Persistence: schema, `Note`, repository
- Priority P0, Complexity M.
- Description: `schema.sql` (`CREATE TABLE IF NOT EXISTS note (id BIGINT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(100) NOT NULL, description VARCHAR(1000) NOT NULL)` plus CHECKs `LENGTH(TRIM(title)) > 0`, `LENGTH(TRIM(description)) > 0`); record `model.Note(long id, String title, String description)`; interface `persistence.NoteRepository` (`insert`, `findAll` ordered by id descending, `findById`, `update` and `delete` returning boolean); `persistence.JdbcNoteRepository` with `JdbcClient`, parameterised SQL only; DB path `./data/notes-v2` (AD-07, no migration). `@Transactional` only where more than one statement runs (A1.8).
- Traceability: REQ-007, REQ-001..005 (storage), BR-008, BR-002/003 (backstop), AD-04, AD-06, AD-07, AD-11, AD-12; security (SQL injection).
- Files: `src/main/resources/schema.sql`; `model/Note.java`; `persistence/NoteRepository.java`, `persistence/JdbcNoteRepository.java`.
- Tests (automated, in-memory H2 via `@JdbcTest` or plain `DataSource`): `JdbcNoteRepositoryTest`: insert returns generated id; findAll empty list; ordering newest first; findById found and missing; update existing and missing id returns false; delete existing and missing returns false; stored value untrimmed (leading/trailing space preserved, AD-12); strings with quotes and SQL fragments stored literally; DB CHECK rejects empty and space-only title/description (backstop); title of 100 and description of 1000 characters stored; schema script is idempotent (runs twice); table has exactly three columns (BR-008).
- Acceptance: `mvn -q test -Dtest=JdbcNoteRepositoryTest` exit 0, counts recorded.
- Dependencies: TASK-004.
- Blocked: indirectly (D1, D2, D4).

### TASK-006 - Service layer
- Priority P0, Complexity S.
- Description: `service.NoteService` (create, list, get, update, delete) over `NoteRepository`; `service.NoteNotFoundException` (unchecked, carries the id; "Note {id} not found"); not-found when `update`/`delete` return false or `findById` empty. No business logic in the controller.
- Traceability: REQ-001..005, REQ-012, BR-007, AD-03, A1.8.
- Files: `service/NoteService.java`, `service/NoteNotFoundException.java`; test helper `service/FakeNoteRepository.java` (in-memory fake, also used if Mockito is unusable).
- Tests: `NoteServiceTest` with the fake (or Mockito if TASK-001 allows): create returns note with id; list empty and populated; get found; get missing throws; update found; update missing throws; delete found; delete missing throws; update does not alter other notes; repository failure propagates unchanged (becomes 500 later).
- Acceptance: `mvn -q test -Dtest=NoteServiceTest` exit 0.
- Dependencies: TASK-005.
- Blocked: indirectly.

### TASK-007 - Request model and validation (AD-17)
- Priority P0, Complexity M.
- Description: `validation.NonBlankText` constraint annotation and validator (fails null, empty and values whose every code point is `Character.isWhitespace` or `Character.isSpaceChar`; does not trim); `web.NoteRequest(String title, String description)` with `@NonBlankText @Size(max=100)` and `@NonBlankText @Size(max=1000)`; messages name the field ("title must not be blank", "title must be at most 100 characters"). Length is UTF-16 code units, values untrimmed (AD-12, AD-17). If D6 is declined, replace `NonBlankText` with `@NotBlank` and change the NBSP test to document acceptance.
- Traceability: REQ-006, BR-001, BR-002, BR-003, BR-004, AD-04, AD-12, AD-17, F-08, F-09.
- Files: `validation/NonBlankText.java`, `validation/NonBlankTextValidator.java`, `web/NoteRequest.java`.
- Tests: `NoteRequestValidationTest` (Jakarta `Validator`): valid; title null, empty, spaces, tab-only, newline-only, NBSP-only (U+00A0), U+2003, U+3000; the same for description; title exactly 100 accepted, 101 rejected; 100 characters plus one trailing space rejected; description exactly 1000 accepted, 1001 rejected; one supplementary character (emoji) counted as 2 (boundary at 99 + emoji = 101 rejected); each violation names the right field; both fields invalid gives two violations.
- Acceptance: `mvn -q test -Dtest=NoteRequestValidationTest` exit 0.
- Dependencies: TASK-004 (can run in parallel with TASK-005/006).
- Blocked: the custom constraint depends on D6; if declined the `@NotBlank` variant is used (task still proceeds). Also indirectly D1, D2.

### TASK-008 - REST controller
- Priority P0, Complexity M.
- Description: `web.NoteController` (`@RestController`, `/api/notes`): POST 201 with `Location` and body; GET list `[]` when empty; GET by id; PUT full replacement; DELETE 204. `@Valid @RequestBody NoteRequest`; explicit `@PathVariable("id")`; no business logic; id in body ignored (AD-13 precedence: validation 400 before not-found 404; non-numeric or out-of-`long` id gives 400; 0 and negative give 404).
- Traceability: REQ-001..005, REQ-006, REQ-010, BR-004, BR-007, AD-03, AD-05, AD-13, AD-11.
- Files: `web/NoteController.java`.
- Tests: `NoteControllerTest` (`@WebMvcTest` + `MockMvc`, service as `@MockitoBean` or a hand-written stub per TASK-001): 201/Location/body; list `[]`; list with items; get 200; get missing 404; put 200; put missing 404; put invalid body to a missing id returns 400 (precedence); put valid body to a missing id 404; delete 204; delete missing 404; body `id` ignored; unknown JSON properties ignored; non-numeric id 400; id above `Long.MAX_VALUE` 400; id 0 and negative 404; validation failures never reach the service (verify no interaction).
- Acceptance: `mvn -q test -Dtest=NoteControllerTest` exit 0.
- Dependencies: TASK-006, TASK-007.
- Blocked: indirectly. Error-body assertions beyond status wait for TASK-009.

### TASK-009 - `ApiError` and `GlobalExceptionHandler`
- Priority P0, Complexity M.
- Description: `web.ApiError(int status, String error, String message, List<FieldError> fieldErrors)`; `web.GlobalExceptionHandler` (`@RestControllerAdvice`) `extends ResponseEntityExceptionHandler`: override `handleExceptionInternal` to build `ApiError` from the received status; override `handleMethodArgumentNotValid` (fieldErrors, 400) and `handleHttpMediaTypeNotSupported` (delegate with 400 and empty headers so no `Accept` header, AD-20); 400 for unreadable body (fixed generic message "Request body is missing or not valid JSON", parser detail never echoed), `HandlerMethodValidationException`, missing parameter, type mismatch; 404 for `NoResourceFoundException`/`NoHandlerFoundException`; 405; 406; `@ExceptionHandler(NoteNotFoundException)` 404; final `@ExceptionHandler(Exception)` 500 with a generic message, details logged only. Exact signatures as confirmed in TASK-001.
- Traceability: REQ-006, REQ-010, BR-004, BR-007, AD-05, AD-14, AD-20, A1.6, 18.5, F-06, F-13(b).
- Files: `web/ApiError.java`, `web/GlobalExceptionHandler.java`.
- Tests: `GlobalExceptionHandlerTest` (`@WebMvcTest` or `@SpringBootTest` + MockMvc): `POST /api/notes/1` 405; `PATCH /api/notes` 405; `PUT /api/notes` 405; `GET /api/unknown` 404 in `ApiError` shape; `GET /unknown.png` 404 `ApiError`; `Accept: application/xml` on `GET /api/notes` 406 `ApiError`; malformed JSON 400 with the generic message and no parser text; empty body 400; wrong `Content-Type` 400 `ApiError` and no `Accept` response header; non-numeric id 400; missing and blank fields 400 with `fieldErrors` naming `title`/`description`; not-found message "Note 99 not found"; unexpected `RuntimeException` from a stubbed service 500 with a generic body and no exception text or stack; after each error a valid request still succeeds (REQ-010).
- Acceptance: `mvn -q test -Dtest=GlobalExceptionHandlerTest,NoteControllerTest` exit 0.
- Dependencies: TASK-008.
- Blocked: indirectly. The 415-to-400 mapping is part of the design in AD-05/AD-20 (no separate decision).

### TASK-010 - Strict JSON scalars
- Priority P1, Complexity S.
- Description: Ensure `{"title":123}`, `{"title":true}`, `{"title":["a"]}` return 400 and are not stored. Use the Jackson 3 default if TASK-001 shows it already rejects; otherwise add a Boot Jackson customizer disabling scalar coercion (a small `config`-style class in `web`, no dependency).
- Traceability: REQ-006, REQ-010, BR-004, AD-17 family, F-13(a), D7.
- Files: `web/JsonConfig.java` (only if needed).
- Tests: `StrictJsonTest` (`@SpringBootTest` + MockMvc): numeric, boolean, array and object titles/descriptions return 400 with a field-or-generic message and no row is created; string values still accepted; a pinned test records the behaviour for later Jackson upgrades.
- Acceptance: `mvn -q test -Dtest=StrictJsonTest` exit 0.
- Dependencies: TASK-009.
- Blocked: YES, D7 (strict scalars; recommended approve). If declined, the pinned test documents the coercion and the task reduces to that.

### TASK-011 - `LocalRequestFilter` and security headers
- Priority P1, Complexity M.
- Description: `web.LocalRequestFilter` (`OncePerRequestFilter`, highest precedence, all paths) per 18.4: sets `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'` and `X-Content-Type-Options: nosniff` on every response and `Cache-Control: no-store` on `/api/**` before the chain runs; Host allow-list `notes.allowed-hosts` (default `127.0.0.1`,`localhost`), host compare case-insensitive and exact, missing Host rejected, Host without port treated as port 80, port must equal `request.getLocalPort()` (never the `server.port` property), bracketed IPv6 parsed without splitting on inner colons (`[::1]` not in default list); Origin on non-GET/HEAD/OPTIONS: present must be `http`, allowed host and local port, `Origin: null` and multiple Origin values rejected, absent allowed; rejection writes 400 `ApiError` JSON itself ("Request rejected: unexpected Host or Origin header", empty `fieldErrors`, never echoing the header value) with `application/json` and the same security headers, and stops the chain. Register as a Spring bean with `@Order(HIGHEST_PRECEDENCE)`.
- Traceability: CON-001, CON-002, AD-10, AD-16, A1.4, 18.4, F-04, R-10, R-16.
- Files: `web/LocalRequestFilter.java`, properties key `notes.allowed-hosts` (optional, in `application.properties`).
- Tests: `LocalRequestFilterTest` (MockMvc, each case sets `Host` and `setLocalPort` explicitly; `@WebMvcTest` if the filter is picked up, else `@SpringBootTest`): allowed `127.0.0.1:8080` and `localhost:8080`; `LOCALHOST:8080` passes; 400 `ApiError` on `/` and `/api/notes` for `evil.example`, missing Host, `127.0.0.1` without port, `127.0.0.1:9999`, `[::1]:8080`, trailing-dot and suffix hosts; POST with `Origin: null`, `http://evil.example`, `http://127.0.0.1:9999` rejected, `http://127.0.0.1:8080` accepted; absent Origin accepted; CSP and nosniff present on 200, 400, 404 and filter-rejected responses; `no-store` on `/api/notes` only; rejected response body does not contain the hostile value; configured extra host allowed. `FilterRandomPortTest` (`@SpringBootTest(RANDOM_PORT)`, JDK `HttpClient` to `127.0.0.1:<port>`) succeeds, proving the port comes from the real local port. `/h2-console` returns 404.
- Acceptance: `mvn -q test -Dtest=LocalRequestFilterTest,FilterRandomPortTest` exit 0.
- Dependencies: TASK-009 (`ApiError`).
- Blocked: YES, D5 (AD-16; recommended approve). If declined, the task is dropped and R-10 acceptance is recorded; TASK-012 still avoids inline JS.

### TASK-012 - Web UI (HTML, CSS, JS)
- Priority P0, Complexity L.
- Description: Rewrite `static/index.html`, `app.js`, `style.css` for the new contract. Single page; form (title input `maxlength=100`, description textarea `maxlength=1000`, Save and Cancel) used for create and edit; list with View/Edit/Delete; detail panel via `GET /api/notes/{id}`; empty-state element "No notes yet. Create your first note." shown only after a successful empty list (not while loading or on error, BR-005); delete uses `window.confirm("Delete this note?")` and sends no request unless accepted (BR-006); alert area (`role="alert"`) shows server `message`/`fieldErrors` for 400 and 404, input kept on 400, list refreshed on 404; Save disabled while a request is in flight (double click creates one note); server text only via `textContent`; no inline `<script>`, no `onclick=`, no inline `style=`, no external URLs, no `innerHTML`; handlers via `addEventListener`; uses `fetch` and `async/await` only; page reachable at `http://127.0.0.1:8080/`.
- Traceability: REQ-002, REQ-003, REQ-005, REQ-006 (UI), REQ-008, REQ-012, REQ-013, BR-005, BR-006, AD-09, AD-16 (no inline JS), A1.7 F-14.
- Files: `src/main/resources/static/index.html`, `app.js`, `style.css`.
- Tests: `StaticUiGuardTest` (plain JUnit reading the classpath resources; guards only, not BR-006 evidence): no `onclick=` or other inline handler attributes, no inline `<script>` bodies, no `style=` attributes, no `innerHTML`, no `http://`/`https://` external URLs in `index.html`/`app.js`/`style.css`, `confirm(` present, empty-state text present, `maxlength` 100 and 1000 present, `index.html` references `app.js` and `style.css`. Behavioural evidence is in TASK-017.
- Acceptance: `mvn -q test -Dtest=StaticUiGuardTest` exit 0; `GET /` serves the page (covered in TASK-013).
- Dependencies: TASK-008, TASK-009.
- Blocked: no decision pending. Behavioural verification waits for TASK-016/017.

### TASK-013 - API integration tests
- Priority P0, Complexity M.
- Description: End-to-end API scenarios on the real wiring over a unique in-memory H2.
- Traceability: REQ-001..006, REQ-010, REQ-012, BR-001..004, BR-007, BR-008, A1.7, A1.12.
- Files: `src/test/java/org/example/notes/NotesApiIntegrationTest.java` (and helpers).
- Tests: `@SpringBootTest(RANDOM_PORT)` with JDK `HttpClient` and MockMvc: full create, list, view, update, delete scenario with the data visible in order (newest first); empty list `[]`; created note shows exact title/description; title of 100 and description of 1000 accepted via the API; 101/1001, missing, null, blank, whitespace-only each 400 with the field named and nothing stored or changed (list unchanged, update leaves stored note identical); update/delete/get nonexistent 404; invalid body to missing id 400; server serves a valid request after each error class (REQ-010); response JSON has exactly `id`, `title`, `description` (BR-008); `GET /` returns the HTML, `/app.js` and `/style.css` return 200 with CSP and nosniff (when TASK-011 present); a DB CHECK is never reached by blank or oversize input (never 500); a note is changed only by explicit PUT or DELETE (REQ-012: a GET, a failed POST and a failed PUT change nothing).
- Acceptance: `mvn -q test -Dtest=NotesApiIntegrationTest` exit 0.
- Dependencies: TASK-008, TASK-009, TASK-010, TASK-012 (TASK-011 for the header assertions; if D5 declined those assertions are dropped).
- Blocked: indirectly (D5/D7 affect a few assertions).

### TASK-014 - Persistence restart test
- Priority P1, Complexity S.
- Description: Prove REQ-007 on a file DB in `@TempDir`.
- Traceability: REQ-007, A1.3, 8, R-12.
- Files: `src/test/java/org/example/notes/PersistenceRestartTest.java`.
- Tests: start the Spring context with `SpringApplicationBuilder` and `spring.datasource.url=jdbc:h2:file:<@TempDir>/notes`, `server.port=0`; create a note via the service/API; close the context; start a new context on the same file; read the note back with identical title and description; schema script re-run is harmless; the test never uses `./data`.
- Acceptance: `mvn -q test -Dtest=PersistenceRestartTest` exit 0.
- Dependencies: TASK-005, TASK-006, TASK-008.
- Blocked: indirectly.

### TASK-015 - Performance (timing) test
- Priority P1, Complexity S.
- Description: Check that each of the five operations completes under 2000 ms on a file DB in `@TempDir` seeded with about 1000 notes.
- Traceability: REQ-009, A-004, F-12, R-08.
- Files: `src/test/java/org/example/notes/PerformanceTest.java`.
- Tests: seed 1000 notes (batch insert, not timed); then time create, list (1000 items), view, update and delete individually through the real HTTP stack (`RANDOM_PORT`, JDK `HttpClient`) and assert each below 2000 ms; print the measured timings to the report log; one warm-up call before measuring (no sleeps). The unpaged list is by design and documented in the test comment.
- Acceptance: `mvn -q test -Dtest=PerformanceTest` exit 0 with the timings recorded. A failure caused by machine load is reported as a failure, not hidden; one retry only, noted as a transient (workflow rule).
- Dependencies: TASK-005, TASK-008, TASK-009.
- Blocked: indirectly.

### TASK-016 - Browser test infrastructure
- Priority P1, Complexity M.
- Description: Test-only support for Playwright: `@Tag("browser")` base class with `@SpringBootTest(webEnvironment=RANDOM_PORT)`, base URL `http://127.0.0.1:<local port>/`; one `Playwright` and `Browser` per class (`@BeforeAll`/`@AfterAll`), fresh `BrowserContext` per test; browser matrix as a parameterised source: Chromium (`playwright.chromium().launch()`) and Firefox (`playwright.firefox().launch()`) required, a launch failure fails the test loudly and is never converted to a skip; `msedge` and `chrome` channels via `setChannel(...)`, skipped through JUnit `Assumptions` with the reason recorded when the channel is not installed; helper to reset state through the API (delete all notes) and unique titles; a listener helper collecting `console` errors, `pageerror` and failed requests; a helper that logs `browser.version()`, Playwright version and skip reasons to the test output (feeds the verification report). Headless, web-first assertions, no sleeps. Re-runs the TASK-001 Part B launch check inside the repo.
- Traceability: REQ-013, AD-19, 18.3, R-15, condition 4/5 of the design review.
- Files: `src/test/java/org/example/notes/browser/BrowserTestSupport.java`, `BrowserMatrix.java`, `BrowserLaunchTest.java`.
- Tests: `BrowserLaunchTest`: each required browser launches and loads `/` with a visible title/heading (Chromium, Firefox fail loudly); `msedge` and `chrome` assert-or-skip with logged reason; version strings logged.
- Acceptance: `mvn -q test -Dgroups=browser -Dtest=BrowserLaunchTest` exit 0, and the run output lists browsers run with versions and browsers skipped; running with the browsers uninstalled (cache removed in a scratch check, or the unit-level rule test for the "required never skips" helper) proves a launch failure fails. Record first-run download size/time if a download occurs.
- Dependencies: TASK-001 (Part B), TASK-003, TASK-012.
- Blocked: YES. D2 (Playwright version in pom) and D8 (browser set and failure policy). Also needs network for the one-off browser download (R-15).

### TASK-017 - Playwright browser scenarios (S1 to S9)
- Priority P1, Complexity L.
- Description: Behavioural UI tests per architecture 18.3, run per browser from the matrix.
- Traceability: REQ-002, REQ-003, REQ-004 (UI edit), REQ-005, REQ-006 (UI), REQ-012, REQ-013, BR-004, BR-005, BR-006, A1.12.
- Files: `src/test/java/org/example/notes/browser/NotesUiBrowserTest.java` (`@Tag("browser")`).
- Tests: S1 empty state visible after a successful empty list and not while loading or on error; S2 create a valid note and see it listed; S3 submit blank/whitespace/over-length values, the alert names the field and the typed input is kept; S4 view shows the detail panel with title and description; S5 edit changes the listed note; S6 delete with `page.onDialog` registered: dialog text "Delete this note?" asserted; dismissed gives a DELETE request counter of 0 and the note is still listed; accepted gives counter 1 and the note is gone (and the empty state returns when it was the last note); S7 a note deleted elsewhere (via API) returns 404 on view, the message is shown and the list refreshes; S8 no `console` error, no `pageerror` and no failed request during S1 to S7 (CSP violations surface as console errors); S9 double-clicking Save creates exactly one note; additionally HTML-looking title (`<b>x</b>`) is displayed as text (stored XSS check).
- Acceptance: `mvn -q test -Dgroups=browser` exit 0; counts per browser recorded; all required browsers (Chromium, Firefox) executed with zero skips; channel browsers executed or skipped with reason.
- Dependencies: TASK-016, TASK-012, TASK-011 (for the CSP console-error check; if D5 declined S8 still runs without CSP expectations).
- Blocked: YES, D2 and D8 (via TASK-016).

### TASK-018 - Packaging and run smoke test
- Priority P1, Complexity M.
- Description: Automated check of `mvn package` and both run modes on the real project (A1.2 item 6). Proposed script `scripts/smoke-test.ps1` (Windows, PowerShell; new directory, see risk P-05) that: runs `mvn -q clean package -DskipTests` (tests were run separately) and asserts the repackaged jar exists; starts `java -jar target/NoteBook-1.0-SNAPSHOT.jar --spring.datasource.url=jdbc:h2:file:<temp>/smoke --server.port=<free port>` as a child process; waits by polling the URL (bounded timeout, no fixed sleeps); curls POST (201), GET list, GET `/` (200 with CSP header), invalid POST (400), unknown path (404); stops only the PID it started; starts again on the same temp DB and verifies the note is still there (persistence); repeats the checks with `mvn spring-boot:run -Dspring-boot.run.arguments=...`; writes commands, exit codes and outputs to a log; removes the temp directory; never touches `./data`. Anything not run is recorded as skipped.
- Traceability: CON-006, REQ-007, REQ-010, A1.2 item 4 and 6, F-02, A1.9, A1.8(d).
- Files: `scripts/smoke-test.ps1` (new), nothing in `src/` or `pom.xml`.
- Tests: the script is the automated test; also asserts the "port already in use" failure message appears when the port is occupied (A1.8).
- Acceptance: `powershell -File scripts/smoke-test.ps1` exit 0; log recorded in `06-implementation.md`/`08-verification.md`.
- Dependencies: TASK-012, TASK-011, TASK-013 (all main code complete), TASK-003.
- Blocked: indirectly (D1, D2, D5).

### TASK-019 - Modularity guard (REQ-011) and static hygiene
- Priority P2, Complexity S.
- Description: Cheap automated guards that support the qualitative review of REQ-011 and REQ-008. They are reported as guards for a "reviewed" status, never as proof.
- Traceability: REQ-011, REQ-008, AD-03, N-08, 18.7.
- Files: `src/test/java/org/example/notes/PackageStructureTest.java` (plain JUnit, scans `src/main/java` imports; no ArchUnit, no new dependency).
- Tests: `web` classes do not import `org.example.notes.persistence`; `persistence` does not import `web` or `service`; `service` does not import `web`; `model` imports nothing from the other layers; no class in `web` contains SQL string concatenation (no `JdbcClient`/`DataSource` import in `web`); no unused Gson import in main code (Gson stays unused, AD-08, D4).
- Acceptance: `mvn -q test -Dtest=PackageStructureTest` exit 0.
- Dependencies: TASK-008, TASK-012.
- Blocked: no.

### TASK-020 - Documentation and changelog
- Priority P2, Complexity S.
- Description: Update `README.md` (run: `mvn spring-boot:run` from the project root, `http://127.0.0.1:8080/`, `java -jar` form, port and DB overrides, one process per H2 file, Host-filter side effect R-16, how to run the tests including `-Dgroups=browser` and `-DexcludedGroups=browser`, first-run Playwright download note); update `CHANGELOG.md` (new Spring Boot build replaces the JDK-server build; Gson kept unused and a removal candidate; new DB path `./data/notes-v2`, old `./data/notebook` untouched; JUnit 5 to 6; Playwright added). The root documents `requirements.md`, `architecture.md`, `design-review.md`, `impl-plan.md` carry the run's approved content (root `impl-plan.md` is written with this plan). No other file.
- Traceability: CON-006, AD-07, R-04, R-05, R-16, project rule "required root documents".
- Files: `README.md`, `CHANGELOG.md`.
- Tests: `DocsGuardTest` is not added (scope creep); verification checks that the commands documented in README were executed in TASK-018/TASK-021 and match.
- Acceptance: every command in the README appears in the recorded smoke or test logs; `git diff --stat` limited to the two files.
- Dependencies: TASK-018, TASK-017.
- Blocked: no (wording of the Gson and data-path notes follows D3/D4 outcomes).

### TASK-021 - Final verification run and report inputs
- Priority P0, Complexity M.
- Description: Run the complete suite and the smoke script, and record the evidence for `08-verification.md` (written by the verifier-release stage): `mvn clean test` (all tests including browser tests), `mvn test -DexcludedGroups=browser` (fast path count), `mvn test -Dgroups=browser` (browser count), `mvn dependency:list`/`dependency:tree`, `scripts/smoke-test.ps1`. The report lists: command, exit code, test counts (total, failures, errors, skipped), failed tests, and for browser tests the browsers actually run with exact versions and the Playwright version, the browsers skipped with the reason, the separate browser test count; states that Chromium and Firefox are Playwright builds (not branded latest stable Chrome and Firefox), that browsers were downloaded from Playwright's CDN, that the JDK 26 support of Boot 4.2.0 is officially unconfirmed (R-01), and that REQ-008 and REQ-011 are "reviewed" (code review plus guards), not "tested". Also confirms `git status` shows no `data/`, `.env`, `.mcp.json` or `target/` files staged.
- Traceability: all REQ and BR (matrix in section 7), REQ-013 reporting rule, N-08, 18.3 Reporting.
- Files: none changed (evidence only); outputs in `docs/runs/20261210-140013/06-implementation.md` and `08-verification.md`.
- Tests: the full suite.
- Acceptance: `mvn clean test` exit 0, real counts recorded; any failure reported, not hidden.
- Dependencies: TASK-001 to TASK-020.
- Blocked: by every blocked task it depends on (D1, D2, D5, D7, D8).

Total: 21 tasks. Code review (stage 6), verification report and PR package (stages 7 and 8) are separate workflow stages after TASK-021 and are not developer tasks; Gate 3 applies before any push or PR.

## 3. Priority summary

| Priority | Tasks | Count |
|---|---|---|
| P0 | TASK-001, 003, 004, 005, 006, 007, 008, 009, 012, 013, 021 | 11 |
| P1 | TASK-002, 010, 011, 014, 015, 016, 017, 018 | 8 |
| P2 | TASK-019, 020 | 2 |
| P3 | none | 0 |

Complexity: S 8 (002, 004, 006, 010, 014, 015, 019, 020), M 11 (001, 003, 005, 007, 008, 009, 011, 013, 016, 018, 021), L 2 (012, 017).

## 4. Dependency order

```
TASK-001 (A) --\
TASK-002 ------+--> TASK-003 [pom, D1 D2 D4] --> TASK-004 --+--> TASK-005 --> TASK-006 --\
                                                            +--> TASK-007 --------------+--> TASK-008 --> TASK-009 --+--> TASK-010 [D7]
                                                                                                                    +--> TASK-011 [D5]
                                                                                                                    +--> TASK-012
TASK-008/009/010/012 --> TASK-013
TASK-005/006/008 --> TASK-014 ;  TASK-005/008/009 --> TASK-015
TASK-001(B) + TASK-003 + TASK-012 --> TASK-016 [D2 D8] --> TASK-017 [D2 D8]
TASK-003/011/012/013 --> TASK-018 ; TASK-008/012 --> TASK-019 ; TASK-017/018 --> TASK-020 ; all --> TASK-021
```

Critical path: Gate 2 decisions D1/D2 -> TASK-001 (A) -> TASK-003 -> TASK-004 -> TASK-005 -> TASK-006 -> TASK-008 -> TASK-009 -> TASK-012 -> TASK-016 (needs TASK-001 B) -> TASK-017 -> TASK-021. Longest chain: 11 tasks after the decisions. Parallelisable after TASK-004: TASK-007 alongside 005/006; after TASK-009: TASK-010, 011, 012, 014, 015 are independent of one another.

## 5. Blocked tasks and why

| Task | Blocked by | Behaviour if the decision is declined |
|---|---|---|
| TASK-001 Part B | D2, D8 (condition 4) | Spike Part B not run; browser tasks stay blocked |
| TASK-003 | D1, D2, D4 | Nothing after it can start; plan re-issued for the alternative (4.1.3, BOM import, or other) |
| TASK-004 to TASK-009, 012 to 015, 018 to 020 | TASK-003 (indirect) | Same |
| TASK-007 | D6 (variant only) | Use `@NotBlank`; NBSP-only values are accepted and documented |
| TASK-010 | D7 | Reduced to the pinned coercion test |
| TASK-011 | D5 | Task dropped; R-10 acceptance recorded; header assertions removed from TASK-013/017 |
| TASK-016, TASK-017 | D2, D8 | Replaced by static guards only, which leaves REQ-013, BR-005, BR-006 without behavioural evidence and needs a new user decision (no manual tests allowed) |
| TASK-021 | all of the above | Report states which parts were not run |

Not blocked by a decision (only by general Gate 2 approval): TASK-001 Part A, TASK-002. D3 (old data) does not block any task; it changes only the README/CHANGELOG wording and a note to the user.

## 6. Testing plan

- Levels and class names are in each task. Summary: unit (`NoteServiceTest`), validation (`NoteRequestValidationTest`), repository (`JdbcNoteRepositoryTest`), web slice (`NoteControllerTest`, `GlobalExceptionHandlerTest`, `LocalRequestFilterTest`, `StrictJsonTest`), integration (`NotesApiIntegrationTest`), guards (`TestIsolationTest`, `StaticUiGuardTest`, `PackageStructureTest`), restart (`PersistenceRestartTest`), timing (`PerformanceTest`), browser (`BrowserLaunchTest`, `NotesUiBrowserTest`, tagged `browser`), packaging (`scripts/smoke-test.ps1`).
- Determinism: in-memory H2 with `${random.uuid}` per context, `@TempDir` for file DBs, unique titles, no sleeps, no network except the one-off Playwright browser download.
- Commands: all tests `mvn clean test`; fast path `mvn test -DexcludedGroups=browser`; browser only `mvn test -Dgroups=browser`; one class `mvn -q test -Dtest=<Class>`. None needs a surefire change.
- Record for every run: command, exit code, counts, failed tests, skipped checks. Never claim a pass that was not executed.
- No manual tests anywhere (user decision 3). REQ-008 and REQ-011 are reported as "reviewed".

## 7. Requirement and business-rule coverage matrix

T = automated test; G = guard test; R = reviewed (qualitative, code review plus guards).

| ID | Tasks | Tests / evidence |
|---|---|---|
| REQ-001 | 005, 006, 007, 008, 013, 017 | JdbcNoteRepositoryTest, NoteServiceTest, NoteControllerTest, NotesApiIntegrationTest, UI S2 (T) |
| REQ-002 | 005, 008, 012, 013, 017 | list tests, empty list `[]`, UI S1/S2 (T) |
| REQ-003 | 008, 009, 012, 017 | NoteControllerTest get 200/404, UI S4 (T) |
| REQ-004 | 006, 008, 013, 017 | update tests incl. 404 and unchanged-on-invalid, UI S5 (T) |
| REQ-005 | 006, 008, 012, 013, 017 | delete tests incl. 404, UI S6 dismiss/accept (T) |
| REQ-006 | 007, 009, 010, 013, 017 | NoteRequestValidationTest, GlobalExceptionHandlerTest, StrictJsonTest, integration, UI S3 (T) |
| REQ-007 | 004, 005, 014, 018 | JdbcNoteRepositoryTest, PersistenceRestartTest, smoke restart (T) |
| REQ-008 | 012, 019, 021 | R (StaticUiGuardTest, PackageStructureTest are guards; not "tested") |
| REQ-009 | 015 | PerformanceTest, file DB, 1000 notes (T) |
| REQ-010 | 009, 010, 013, 018 | GlobalExceptionHandlerTest recovery, integration recovery, smoke (T) |
| REQ-011 | 019, 021 | R (PackageStructureTest guard; code review) |
| REQ-012 | 006, 012, 013, 017 | integration "only explicit PUT/DELETE changes data", UI S6 (T) |
| REQ-013 | 001B, 016, 017 | BrowserLaunchTest, NotesUiBrowserTest on Chromium, Firefox (required), msedge/chrome (optional, skip recorded) (T) |
| BR-001 | 007, 009, 013, 017 | validation tests missing/null, 400 field named (T) |
| BR-002 | 005, 007, 013, 017 | blank/whitespace/NBSP tests; DB CHECK as backstop only (T) |
| BR-003 | 005, 007, 013 | 100/101, 1000/1001 boundaries, supplementary character (T) |
| BR-004 | 007, 009, 013, 017 | `ApiError` body and message tests (T) |
| BR-005 | 008, 012, 017 | `[]` API test, StaticUiGuardTest (G), UI S1 (T) |
| BR-006 | 012, 017 | UI S6 dialog and request counter (T); `confirm(` static check (G) |
| BR-007 | 006, 008, 009, 013 | 404 on GET/PUT/DELETE, precedence tests (T) |
| BR-008 | 005, 013 | three-column table test, JSON shape test (T) |
| CON-001 | 004, 011, 018 | bind address property test, filter tests (T) |
| CON-002 | 003, 019 | no security starter in `dependency:tree`, no login path (verification check) |
| CON-003, CON-004 | 004, 013 | multipart disabled; no such endpoints (405/404 tests) |
| CON-005 | 003, 021 | no outbound dependency; reviewed |
| CON-006 | 018, 020 | smoke test, README |
| CON-007 | 003, 021 | `dependency:list` shows Java 26 release, H2, Gson kept; JUnit 6 and Playwright per user decisions |
| CON-008 | 001, 003, 018, 021 | spike, `mvn package`/`spring-boot:run`, full suite on JDK 26 |
| AD-16 | 011, 012 | LocalRequestFilterTest, FilterRandomPortTest, UI S8 (T) |
| AD-17 | 007 | NoteRequestValidationTest (T) |

Every REQ-001 to REQ-013 and BR-001 to BR-008 is mapped. REQ-008 and REQ-011 are the only items reported "reviewed", not "tested".

## 8. Gate 2 decisions still open (final list, architecture 18.10)

Already decided by the user (not re-asked): Spring Boot 4.x with JUnit 6 and CON-007 relaxed, Java 26; deletion and update of old code; no manual tests; Playwright test-scope dependency with browser download.

| # | Decision | Recommendation | Tasks affected |
|---|---|---|---|
| D1 | Boot 4.2.0 or 4.1.3, and acceptance that official JDK 26 support is unconfirmed (R-01). Evidence: spike green on both on JDK 26.0.2; TASK-001 re-verifies on the real stack | 4.2.0, risk recorded in the verification report | 003 and all after |
| D2 | Approve the actual `pom.xml` change: Boot parent, three starters plus two test starters, removal of explicit `junit-jupiter` 5.14.4, `spring-boot-maven-plugin` declaration, Playwright 1.65.1 (or 1.65.2 if TASK-001 prefers it), keep or drop explicit compiler 3.15.0 and surefire 3.5.4 | Approve; Playwright 1.65.1 explicit; compiler/surefire decision by TASK-001 evidence (default: let the parent manage them) | 001B, 003, 016, 017 |
| D3 | Old `./data/notebook`: does it hold notes to keep; approve `./data/notes-v2` and no migration (R-04) | Approve the new path and no migration; user answers the data question (a one-off copy is cheap if needed; not planned) | 020 wording only |
| D4 | Gson: keep unused, use, or remove | Keep unused, flag as removal candidate in CHANGELOG | 003, 019 |
| D5 | AD-16: `LocalRequestFilter`, CSP, nosniff, no-store, no inline JS (rules in 18.4) or accept DNS-rebinding risk R-10 | Approve the hardening | 011, 012, 013, 017 |
| D6 | AD-17: UTF-16 length counting, untrimmed storage, custom Unicode-aware non-blank constraint, or default `@NotBlank` | Accept as designed | 007, 013 |
| D7 | Strict JSON scalars; optional body-size limit; Mockito surefire `argLine` only if TASK-001 needs it | Approve strict scalars; body limit and `argLine` only if needed (each needs separate approval if raised) | 010, 003 |
| D8 | Browser set and failure policy: Chromium and Firefox required (fail loudly), `msedge`/`chrome` channels skipped and recorded if absent, UI tests tagged `browser` in default `mvn test`; alternatives: all browsers required, or a separate profile (surefire change) | Recommended policy | 001B, 016, 017, 021 |

## 9. Risks

| ID | Risk | Mitigation in this plan |
|---|---|---|
| R-01 | Boot 4.2.0 on JDK 26 officially unconfirmed | TASK-001, TASK-018, TASK-021 on the real stack; stated in the verification report; D1 |
| R-11/R-14 | Spring 7.1, Jackson 3 and Hibernate Validator 9 behaviour differs from older docs | TASK-001 confirms signatures and coercion before feature code |
| R-15 | Playwright first-run download, proxy/offline failure, JDK 26 unverified, branded Chrome/Firefox not tested | TASK-001B, TASK-016 fail-loudly rule, report lists versions and skips; D8 |
| R-16 | Host filter rejects other host names, ports or proxies | Documented in README; configurable allow-list |
| R-17 | Mockito dynamic-agent warning may become an error | No-Mockito fallback in TASK-001 and TASK-006 (fake repository); D7 for `argLine` |
| R-04 | Old DB not migrated | D3, README/CHANGELOG |
| R-05 | Gson unused | D4; CHANGELOG |
| R-08 | Timing test flakiness | Generous 2 s bound, file DB in `@TempDir`, one documented retry |
| R-12 | Tests polluting `./data` | TASK-004 test properties and guard test |
| P-01 | The design review was not re-run on architecture iteration 3 | Review said none needed if conditions are carried; the user can request a review at Gate 2 |
| P-02 | A first `mvn test` is slow because of browser download | Fast path `-DexcludedGroups=browser` |
| P-03 | `@WebMvcTest` may not pick up the filter bean | TASK-001 confirms; fallback `@SpringBootTest` + MockMvc |
| P-04 | Surefire with JUnit 6 and `-Dgroups`/`-DexcludedGroups` on the parent-managed surefire not yet exercised | TASK-001 runs both options |
| P-05 | `scripts/` is a new top-level directory (a structure addition not in the architecture) | Flagged for Gate 2 acceptance with the plan; alternative is to record the smoke steps as commands in `06-implementation.md` run by the developer (still automated commands, not a manual test) |
| P-06 | Deleting old code removes tests that covered old features (idempotency, timestamps) | Intentional (AD-01, BR-008); history retained |

## 10. Implementation sequence

1. Gate 2: the user approves architecture iteration 3, this plan, and decides D1 to D8 (the pom change is approved explicitly).
2. TASK-001 Part A (scratch spike); record results. If it fails, adjust the plan (fallbacks) and re-submit before continuing.
3. TASK-002 (deletion commit).
4. TASK-003 (pom commit), then TASK-001 Part B (Playwright launch) once D2/D8 are approved.
5. TASK-004, then TASK-005, TASK-006 and TASK-007 (TASK-007 may run in parallel).
6. TASK-008, TASK-009, then TASK-010 and TASK-011 (parallel).
7. TASK-012, TASK-013, then TASK-014 and TASK-015.
8. TASK-016, TASK-017 (browser).
9. TASK-018, TASK-019.
10. TASK-020, TASK-021.
11. Code review (stage 6, `code-reviewer`), verification report (stage 7), PR package (stage 8), Gate 3 before any push or PR.

Suggested commits: one per task or logical group; TASK-002 and TASK-003 are separate commits; no push without Gate 3.

## Approval

- Status: submitted, awaiting Gate 2. The orchestrator must obtain explicit user approval of this plan, the architecture and the decisions D1 to D8 before the `developer` starts.
- Next agent after Gate 2: `developer`.

---

Update (run 20261215-023242): P-06 above (idempotency tests intentionally removed) no longer holds. Duplicate-safe create was reintroduced and covered by new tests; see `docs/runs/20261215-023242/05-plan.md` and `06-implementation.md`.
