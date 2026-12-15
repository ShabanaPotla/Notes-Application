> Root architecture document for the Spring Boot new build (run 20261210-140013). Status: iteration 3 (Addendum 1 in section 17, Addendum 2 in section 18), not approved.
> This replaces the previous root `architecture.md` from run 20261201-133702 (baseline of the JDK HttpServer implementation, kept in git history and at `docs/runs/20261201-133702/03-architecture.md`).
> Source of truth for this run: `docs/runs/20261210-140013/03-architecture.md`.




# Architecture: Notes Application (Spring Boot new build)

Status: iteration 3 of the architecture (Addendum 1, section 17, responds to design review 1 and three user decisions; Addendum 2, section 18, responds to design review 2 and two further user decisions: errata and Playwright). Where Addendum 2 conflicts with anything earlier, Addendum 2 wins. NOT approved. Approval happens at Gate 2 by the user.

Gate 1 check: `state.json` records `approvals.gate1: approved` (user, direct, 2026-12-10), including CON-008 (add Spring Boot, keep Java 26 and the existing H2, JUnit and Gson versions). `01-requirements.md` is marked approved.

Supersedes: the architecture of run 20261201-133702 (`docs/runs/20261201-133702/03-architecture.md`, a baseline of the JDK `HttpServer` implementation). That document is not edited.

## 1. Architecture overview

A single-process, single-user, local web application. One Spring Boot JVM serves a static HTML/CSS/JS single-page UI and a JSON REST API under `/api/notes` on an embedded Tomcat bound to `127.0.0.1`. Notes (id, title, description only) are stored in an embedded H2 file database accessed with Spring JDBC. No authentication, no external services (CON-001, CON-002, CON-005, CON-006, BR-008).

## 2. Architecture style

Layered monolith: Controller -> Service -> Repository, with a thin static frontend. Layers map to REQ-011 (modular code). No JPA, no Spring Security, no actuator, no template engine: not needed for 5 operations on one table (avoid unnecessary dependencies).

## 3. Technology stack

| Concern | Choice | Reason |
|---|---|---|
| Java | release 26 (unchanged) | CON-007, CON-008 |
| Framework | Spring Boot 4.2.0 via `spring-boot-starter-parent` (Spring Framework 7.1.0, Tomcat 11.0.27, Hibernate Validator 9.1.6.Final, Jackson 3.1.8). User decision (CON-007 relaxed). Observed: 5 spike tests and a packaged run passed on JDK 26.0.2 (4.2.0 and 4.1.3); official JDK 26 support unconfirmed (A1.1) | CON-008 |
| Web | `spring-boot-starter-webmvc` (Spring MVC) | REST + static resources |
| Validation | `spring-boot-starter-validation` (Bean Validation) | BR-001..003, declarative, one place |
| Data access | `spring-boot-starter-jdbc` (`JdbcClient`) | Small schema, no ORM; fits REQ-011 |
| Database | H2 2.5.252 (existing, runtime scope) file mode | REQ-007, CON-007 |
| JSON | Jackson 3 (Spring Boot 4 default, `tools.jackson`) | See decision AD-08 for the Gson question |
| Frontend | Plain HTML, CSS, JavaScript (`fetch`), no libraries | CON-007, REQ-008 |
| Tests | JUnit 6.1.3 (Boot-managed; user-approved replacement of JUnit 5.14.4), `spring-boot-starter-webmvc-test` and `spring-boot-starter-jdbc-test` (Mockito 5.24.0, MockMvc, AssertJ). All tests automated; no manual tests (A1.12) | User decisions 1 and 3, rules: deterministic, no external deps |
| Browser tests | Playwright for Java 1.65.1, test scope, explicit version (not in the Boot BOM); headless Chromium and Firefox (Playwright builds, required) and Edge channel (optional, skipped and recorded if absent); browsers download on first run. Dependency and download approved by the user; the actual pom change is pending Gate 2 (section 18.3) | User decision 4; REQ-013, BR-005, BR-006, REQ-002, REQ-003, REQ-012 |
| Build | Maven; Boot parent supplies plugin management, `-parameters` and `repackage`; `spring-boot-maven-plugin` added; see A1.2 | CON-007 (relaxed), CON-008 |

## 4. Component diagram (textual)

```
Browser (Chrome/Edge/Firefox)
   |  GET /, /app.js, /style.css            (static resources)
   |  JSON over HTTP  /api/notes ...
   v
[Embedded Tomcat, 127.0.0.1:8080]
   v
NoteController  --(validated NoteRequest)-->  NoteService  -->  NoteRepository (interface)
        |                                          |                    |
        |                                          |                    v
GlobalExceptionHandler  <--- NoteNotFoundException                JdbcNoteRepository (JdbcClient)
 (400 / 404 / 500 JSON)                                                 |
                                                                        v
                                                         H2 file DB ./data/notes-v2  (table note)
```

## 5. Component responsibilities and package structure

Base package `org.example.notes` (existing convention: `config`, `model`, `persistence`, `service`, `validation`, `web`, plus `NotesApplication`). The existing names are reused where the role is unchanged.

| Class / resource | Package | Responsibility | Traces to |
|---|---|---|---|
| `NotesApplication` | `org.example.notes` | `@SpringBootApplication` entry point (replaces the current class of the same name) | CON-008 |
| `Note` | `model` | Record `(long id, String title, String description)`; no other attributes | BR-008, REQ-001 |
| `NoteRequest` | `web` | Record request body: title carries the custom Unicode-aware non-blank constraint (AD-17) + `@Size(max=100)`, description the same constraint + `@Size(max=1000)`; the custom constraint also fails null, so a missing field is rejected. Plain `@NotBlank` is not used because it accepts an NBSP-only value (observed, A1.1) | BR-001..003, REQ-006 |
| `NoteController` | `web` | `@RestController` for `/api/notes`; maps HTTP to service calls; `@Valid` on bodies; no business logic | REQ-001..005 |
| `GlobalExceptionHandler` | `web` | `@RestControllerAdvice`; converts exceptions to the single `ApiError` JSON shape (section 10) | BR-004, BR-007, REQ-010 |
| `ApiError` | `web` | Record `(int status, String error, String message, List<FieldError> fieldErrors)` (named `ApiError`, not `ErrorResponse`, to avoid a clash with `org.springframework.web.ErrorResponse`, 18.5) | BR-004 |
| `NonBlankText` (name fixed in the plan) | `validation` | Custom Bean Validation constraint and validator: fails null, empty and Unicode whitespace-only values (including NBSP); does not trim | BR-001, BR-002 (AD-17) |
| `LocalRequestFilter` | `web` | `OncePerRequestFilter`, first in order: Host and Origin checks, CSP, nosniff and no-store headers; writes its own `ApiError` JSON on rejection (A1.4, 18.4) | CON-001, AD-16 |
| `NoteService` | `service` | Use cases create, list, get, update, delete; throws `NoteNotFoundException`; transaction boundary (`@Transactional`) | REQ-001..005, REQ-012 |
| `NoteNotFoundException` | `service` | Unchecked; carries the id | BR-007 |
| `NoteRepository` | `persistence` | Interface: `insert`, `findAll`, `findById`, `update`, `delete` (boolean results for found/not found) | REQ-007 |
| `JdbcNoteRepository` | `persistence` | `JdbcClient` implementation, parameterised SQL only | REQ-007, security |
| `schema.sql` | `src/main/resources` | `CREATE TABLE IF NOT EXISTS note (id BIGINT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(100) NOT NULL, description VARCHAR(1000) NOT NULL)` plus non-blank CHECK constraints (defence in depth) | REQ-007, BR-002, BR-003, BR-008 |
| `application.properties` | `src/main/resources` | `server.address=127.0.0.1`, `server.port=8080`, datasource URL `jdbc:h2:file:./data/notes-v2`, `spring.sql.init.mode=always`, `spring.h2.console.enabled=false`, `spring.jpa`/actuator absent, `server.error.whitelabel.enabled=false` | CON-001, CON-006 |
| `index.html`, `style.css`, `app.js` | `src/main/resources/static` | Single-page UI (section 7.3) | REQ-008, BR-005, BR-006, REQ-013 |

The `config` package (`AppConfig` with custom `notebook.port` / `notebook.db.path` system properties) is replaced by Spring Boot externalised configuration (`server.port`, `spring.datasource.url`).

## 6. Data flow

1. Create: UI form -> `POST /api/notes` JSON -> Jackson binds `NoteRequest` -> Bean Validation (`@Valid`) -> on failure `MethodArgumentNotValidException` -> 400 with `fieldErrors`; on success `NoteService.create` -> `JdbcNoteRepository.insert` -> generated id -> 201 + `Location` + `Note` JSON -> UI reloads list.
2. List: `GET /api/notes` -> `findAll` ordered by id descending (newest first) -> 200 JSON array (`[]` when empty). UI shows the empty-state element when the array is empty (BR-005).
3. View: `GET /api/notes/{id}` -> found: 200 `Note`; not found: `NoteNotFoundException` -> 404.
4. Update: `PUT /api/notes/{id}` -> validation as in create -> `update` returns 0 rows -> 404, else 200 with updated `Note`. Full replacement of both fields (no partial update).
5. Delete: UI shows confirmation (BR-006); only if accepted, `DELETE /api/notes/{id}` -> 204, or 404 if absent. Cancelling makes no request.

Precedence when both apply (invalid body for a missing id): 400 first, because validation runs before the controller method.

## 7. API and integration design

### 7.1 REST API

| Method and path | Request | Success | Errors |
|---|---|---|---|
| `POST /api/notes` | `{"title","description"}` | 201 `Note`, `Location: /api/notes/{id}` | 400 |
| `GET /api/notes` | none | 200 `[Note,...]`, `[]` if none | none expected (500 only on fault) |
| `GET /api/notes/{id}` | none | 200 `Note` | 400 (non-numeric id), 404 |
| `PUT /api/notes/{id}` | `{"title","description"}` | 200 `Note` | 400, 404 |
| `DELETE /api/notes/{id}` | none | 204 | 400 (non-numeric id), 404 |

`Note` JSON: `{"id":1,"title":"...","description":"..."}`. Unknown JSON properties in a request are ignored (Spring Boot default); `id` in a body is never used.

### 7.2 Validation rules (single source: `NoteRequest`)

| Rule | Mechanism | Result |
|---|---|---|
| BR-001 missing or null field | custom non-blank constraint (AD-17; null fails) | 400, field named |
| BR-002 blank or whitespace-only (Unicode-aware, including NBSP) | custom non-blank constraint (AD-17) | 400, field named |
| BR-003 title > 100, description > 1000 | `@Size(max=...)` | 400, field named; exactly 100 / 1000 accepted |
| Malformed or empty JSON body, wrong content type | `HttpMessageNotReadableException`, `HttpMediaTypeNotSupportedException` | 400 (415 for wrong media type is Spring default; decision: map it to 400 as well so BR-004 holds for every bad request; override approach in 18.5) |
| Non-numeric `{id}` | `MethodArgumentTypeMismatchException` | 400 |

Values are stored as given (no trimming); validation judges the raw value. `@Size` counts UTF-16 code units, which is equal to or stricter than the H2 `VARCHAR` character limit, so a value accepted by validation always fits the column.

### 7.3 Web UI

Single page, no navigation, no framework (REQ-008).
- A form (title input with `maxlength=100`, description textarea with `maxlength=1000`, Save and Cancel buttons) used for both create and edit.
- A notes list showing the title only (run 20261215-023242, D-2), each with View/Edit/Delete controls; View and Edit show the description. A `role="status"` region (`#status`, separate from the `role="alert"` area) shows success messages for create, update and delete. "View" (REQ-003) displays the single note fetched via `GET /api/notes/{id}` in a detail panel.
- Empty state (BR-005): a visible element with the text "No notes yet. Create your first note." shown only when the list is empty and not on error.
- Delete (BR-006): `window.confirm("Delete this note?")`; no request unless accepted.
- Errors: a message area (`role="alert"`) displays the server `message` / `fieldErrors` for 400 and 404; on 404 the list is refreshed.
- All server text is written with `textContent` (never `innerHTML`), preventing stored XSS.
- Uses only `fetch`, `async/await`, `<dialog>`-free markup supported by the latest Chrome, Edge and Firefox (REQ-013).
- The existing `static/*` files were rewritten for this contract (they targeted the previous API with idempotency headers and timestamps). Update, run 20261215-023242: an optional `Idempotency-Key` header was reintroduced in a simpler form; see the addendum at the end of this document.

### 7.4 External integrations

None at runtime. Confluence and GitHub are used only by the SDLC framework, not by the application.

## 8. Data storage design

- H2 2.5.252 file database `jdbc:h2:file:./data/notes-v2` (path is a new name, see AD-07). `./data/` is already git-ignored.
- Table `note(id BIGINT AUTO_INCREMENT PK, title VARCHAR(100) NOT NULL, description VARCHAR(1000) NOT NULL)` (plus the `create_request` key table, see the addendum), checks `LENGTH(TRIM(title)) > 0` and `LENGTH(TRIM(description)) > 0`. No timestamps (BR-008).
- Schema created by `schema.sql` (`IF NOT EXISTS`), idempotent on every start; data survives restart (REQ-007). H2 closes cleanly on Spring context shutdown. No migration tool (single table, YAGNI).
- Tests use an in-memory H2 with a unique name per context (no shared file).

## 9. Security architecture

Scope per A-005 and CON-001/002: accident and invalid input, not malicious actors; baseline hygiene still applies.
- Bind to loopback only (`server.address=127.0.0.1`): not reachable from the network (CON-001).
- H2 web console disabled; no actuator; whitelabel error page off, so no stack traces or internal detail in responses.
- SQL: only parameterised `JdbcClient` statements (no string concatenation).
- XSS: UI uses `textContent`; Jackson returns `application/json`; `X-Content-Type-Options: nosniff`, the CSP and the Host check are set by `LocalRequestFilter` (A1.4, 18.4); no framework default is relied on.
- CSRF/CORS: no cookies or sessions and no CORS enabled; the UI is same-origin.
- No credentials, tokens or `.env` involved; nothing secret in `application.properties`.
- Request size bounded by validation and Tomcat defaults; `spring.servlet.multipart.enabled=false` (no attachments, CON-004).

## 10. Error handling

One JSON shape for every error: `{"status":400,"error":"Bad Request","message":"Validation failed","fieldErrors":[{"field":"title","message":"title must not be blank"}]}` (`fieldErrors` empty or absent for non-field errors).

| Condition | Exception | HTTP | Handler |
|---|---|---|---|
| Field validation | `MethodArgumentNotValidException` | 400 | `GlobalExceptionHandler` |
| Unreadable JSON, wrong media type, bad id type | see 7.2 | 400 | same |
| Note not found | `NoteNotFoundException` | 404 with message "Note {id} not found" | same |
| Unknown path | Spring default | 404 JSON (`NoHandlerFoundException`/`NoResourceFoundException` mapped to the same shape) | same |
| Unexpected exception (DB failure) | `Exception` | 500 with generic message; details logged server-side, never returned | same |
| Host or Origin rejected | none (servlet filter, before MVC) | 400, same `ApiError` shape | `LocalRequestFilter` writes the JSON itself (18.4) |

The application stays up after any of these (REQ-010). Messages name the invalid field (REQ-006). The UI shows the message and keeps the user's input in the form on 400.

## 11. Testing architecture

All tests deterministic, no network at test time (the one-off Playwright browser download is the only exception, 18.3), no production dependency, no test-order dependency; H2 in-memory with unique names (file DB in `@TempDir` only for restart and performance), fixed inputs, no sleeps.

| Level | What | Tools | Traces to |
|---|---|---|---|
| Unit | `NoteService` with a fake or Mockito `NoteRepository`: create/list/get/update/delete, not-found paths | JUnit 6, Mockito | REQ-001..005, BR-007 |
| Validation | `NoteRequest` via `Validator`: missing, blank, whitespace, 100/101 title, 1000/1001 description | JUnit | REQ-006, BR-001..003 |
| Repository | `JdbcNoteRepository` against in-memory H2 (`@JdbcTest` or plain `DataSource`): CRUD, ordering, non-blank constraint | JUnit | REQ-007 |
| Web slice | `@WebMvcTest(NoteController)` + `MockMvc`: status codes 201/200/204/400/404, error body shape, malformed JSON, non-numeric id | MockMvc | REQ-006, REQ-010, BR-004, BR-007 |
| Integration | `@SpringBootTest` + `MockMvc` over in-memory H2: full create-list-view-update-delete scenario; empty list returns `[]`; invalid input leaves stored data unchanged; server serves a following valid request after errors | JUnit | REQ-001..006, REQ-010, REQ-012 |
| Persistence restart | Start the context on a file DB in `@TempDir`, create a note, close, start again, read it | `SpringApplicationBuilder` | REQ-007 |
| Performance | Each of the five operations asserted under 2000 ms on a file DB in `@TempDir` seeded with 1000 notes (A1.7, F-12) | JUnit | REQ-009 |
| Browser | Playwright (Java), headless, `@SpringBootTest(RANDOM_PORT)` on `http://127.0.0.1:<port>/`: Chromium and Firefox (Playwright builds, required, fail loudly), channel `msedge` (and optional `chrome`, skipped and recorded if absent). Scenarios: empty state, create, validation message and kept input, view, edit, delete cancel (`page.onDialog` dismiss, request counter 0, note still listed) and accept (counter 1, note gone), no console, page or CSP errors. Tagged `@Tag("browser")`, run in default `mvn test`. Static assertions (no inline script, no `innerHTML`, no external URLs, `confirm(` present) are kept only as cheap guards, not as BR-006 evidence (A1.12, 18.3) | Playwright, JUnit | BR-005, BR-006, REQ-002, REQ-003, REQ-006 (UI), REQ-012, REQ-013 |

There are no manual tests (user decision 3); the automated evidence per requirement is in A1.12 (rewritten in Addendum 2). REQ-008 and REQ-011 are qualitative: they are reported as "reviewed" (code review plus static guards), never as "tested" or "passed" (N-08). The existing tests for the replaced code are removed together with that code (section 12.2).

## 12. Deployment considerations

### 12.1 Java 26 / Spring Boot compatibility finding (CON-008)

Current finding: A1.1. Spring Boot 4.2.0 (alternative 4.1.3) built and passed 5 spike tests and a packaged run on JDK 26.0.2 in this environment; official JDK 26 support is unconfirmed (R-01). The iteration 1 evidence for Boot 3.5.16 (2 spike tests; 3.5 needed a `junit-bom` override and is believed to be outside open-source support) is withdrawn together with that recommendation; Boot 4 was chosen by the user.

### 12.2 Proposed `pom.xml` changes (PROPOSAL ONLY, not applied; Gate 2 approval of the actual pom change is still required)

Current proposal: A1.2 plus the Playwright dependency below. Summary:
- Add `<parent>` `org.springframework.boot:spring-boot-starter-parent:4.2.0`, `<relativePath/>`.
- Keep `maven.compiler.release` 26, `project.build.sourceEncoding`, H2 2.5.252 (runtime), Gson 2.15.0 (unused). Remove the explicit `junit-jupiter` 5.14.4 (JUnit 6.1.3 arrives through the test starters).
- Add `spring-boot-starter-webmvc`, `spring-boot-starter-validation`, `spring-boot-starter-jdbc`; test scope `spring-boot-starter-webmvc-test`, `spring-boot-starter-jdbc-test`.
- Declare `spring-boot-maven-plugin` in `<build><plugins>` so that `repackage` binds (the parent only manages it).
- Add Playwright (user-approved dependency; version explicit because it is not in the Boot BOM):
```xml
<dependency>
  <groupId>com.microsoft.playwright</groupId>
  <artifactId>playwright</artifactId>
  <version>1.65.1</version>
  <scope>test</scope>
</dependency>
```
Version evidence and caveats: 18.3. The explicit compiler 3.15.0 and surefire 3.5.4 versions are kept or dropped in favour of the parent-managed ones by the plan, verified either way (A1.2 item 2).

### 12.3 Existing code from earlier runs: replace, not migrate

Decision AD-01 (approved by the user, user decision 2; executed as its own plan task and commit): the earlier JDK `HttpServer` implementation is replaced. Reasons: the requirements are a new build (Q-001), the framework changes (Spring Boot), and much of the old code is out of the new scope (idempotency keys, `RequestGuard`, `SecurityHeaders`, timestamps `created_at`/`updated_at` which BR-008 forbids, `ConflictException`, `ServiceBusyException`).

| Existing | Action |
|---|---|
| `Main`, `NotesApplication` (JDK server wiring), `config/AppConfig` | Remove; new `NotesApplication` is the Spring Boot class |
| `web/*` (`NotesServer`, `NotesApiHandler`, `Json`, `ErrorMapper`, `RequestGuard`, `SecurityHeaders`, `StaticResourceHandler`, `NoteRequest`, exceptions) | Remove; replaced by `NoteController`, `GlobalExceptionHandler`, `NoteRequest` (new) |
| `model/Note`, `NoteInput`, `CreateResult`, `ConflictException`, `ServiceBusyException`, `NotFoundException` | Replace by `Note` record and `NoteNotFoundException` |
| `persistence/Database`, `PayloadHash`, `PersistenceException`, `JdbcNoteRepository`, `NoteRepository` | Replace by new `NoteRepository` / `JdbcNoteRepository` (names reused) and `schema.sql` |
| `validation/NoteValidator`, `ValidationException` | Replace by Bean Validation on `NoteRequest` |
| `service/NoteService` | Rewrite for the new interface |
| `static/index.html`, `app.js`, `style.css` | Rewrite for the new API (BR-005, BR-006) |
| `src/test/**` | Remove tests of removed code; new tests per section 11 |
| Existing local database `./data/notebook` | Not read or migrated. Its schema has `created_at`/`updated_at NOT NULL` columns and an `idempotency_key` table that conflict with BR-008. The new build uses `./data/notes-v2`. Old data stays untouched on disk; no migration is in scope (flagged, AD-07) |

The old code remains in git history (commit 2b63583) and in the prior run artifacts.

### 12.4 Running

`mvn spring-boot:run` from the project root, open `http://127.0.0.1:8080/` (`java -jar target/NoteBook-1.0-SNAPSHOT.jar` also supported, see A1.2; port and path notes in A1.9). Local only, no container, no cloud (CON-005, CON-006). Port and DB path overridable by standard Spring properties.

## 13. Architectural decisions

| ID | Decision | Alternatives rejected | Traces to |
|---|---|---|---|
| AD-01 | Replace the existing JDK-HttpServer code with a Spring Boot layered application | Migrate (carries out-of-scope features and timestamp schema); keep both | Q-001, CON-008, BR-008 |
| AD-02 | Spring Boot 4.2.0 via `spring-boot-starter-parent`; JUnit 6 and Boot-managed versions accepted (user decision, CON-007 relaxed); H2 2.5.252 and Gson 2.15.0 kept explicit (revised in A1.10; replaces 3.5.16 + BOM) | Boot 3.5.16 (unsupported line, kept JUnit 5); Boot 4 on JUnit 5 (speculative) | CON-007 (relaxed), CON-008 |
| AD-03 | Layered Controller/Service/Repository, packages under `org.example.notes` | Single class, hexagonal (over-engineered) | REQ-011 |
| AD-04 | Bean Validation on `NoteRequest` as the single validation source plus DB CHECK constraints as backstop | Manual validator class; DB-only validation | BR-001..003, REQ-006 |
| AD-05 | One `ApiError` JSON via `@RestControllerAdvice`; 400 for every bad request including malformed JSON, wrong media type, bad id | Spring default error bodies | BR-004, BR-007, REQ-010 |
| AD-06 | `JdbcClient` over JPA | JPA/Hibernate (extra dependency, heavier for one table) | REQ-007, REQ-011 |
| AD-07 | New DB file `./data/notes-v2`; schema by `schema.sql`; no migration of old data | Reuse `./data/notebook` (schema conflict) | REQ-007, BR-008 |
| AD-08 | Jackson (Boot default) for the API; Gson dependency kept in `pom.xml` but unused by the application code | Switch Spring's JSON mapper to Gson (worse record and validation tooling); remove Gson (needs approval) | CON-007 |
| AD-09 | Plain static HTML/CSS/JS, `textContent` rendering, native `confirm()` for delete | Template engine, SPA framework, custom modal | REQ-008, BR-005, BR-006, REQ-013 |
| AD-10 | Server on 127.0.0.1 only, no auth, no actuator, H2 console off | Bind all interfaces | CON-001, CON-002 |
| AD-11 | List ordered newest first (id descending); full-replacement PUT | Oldest first; PATCH | REQ-002, REQ-004 (ordering not specified in requirements; design choice) |
| AD-12 | Values stored untrimmed | Trim on save | BR-002 (not specified; design choice) |
| AD-19 | Automated UI tests with Playwright for Java 1.65.1 (test scope), Chromium and Firefox required, Edge and Chrome channels optional, tagged `browser`, in default `mvn test` (user-approved dependency; pom change pending Gate 2) | Selenium; static-only UI tests; separate Maven profile (needs surefire change) | REQ-013, BR-005, BR-006, REQ-002, REQ-003, REQ-006, REQ-012 |
| AD-20 | `ApiError` record name; `handleHttpMediaTypeNotSupported` overridden to return 400 (18.5) | Keep `ErrorResponse` (clash with Spring type) | BR-004 |

## 14. Risks and trade-offs

| ID | Risk / trade-off | Mitigation |
|---|---|---|
| R-01 | Revised (A1.10): Boot 4.2 on JDK 26, official support unconfirmed; spike green on 4.2.0 and 4.1.3; real stack re-verified in TASK-001 | Plan task TASK-001; user accepts at Gate 2 |
| R-02 | Retired: no `junit-bom` override needed with Boot 4 (JUnit 6 managed); effective versions still checked with `mvn dependency:list` and `dependency:tree` | A1.2 |
| R-03 | AD-01 deletes committed code and tests | Deletion approved by the user (decision 2); separate plan task and commit; history retained |
| R-04 | Old database file not migrated; any existing personal notes are not shown | Flag to user; stays on disk |
| R-05 | Gson kept but unused (dead dependency) | Human decides at Gate 2: keep, use as JSON mapper, or remove (AD-08) |
| R-06 | Replaced by AD-16 and R-10 (A1.4) | Gate 2 decision |
| R-07 | Replaced by R-15 (Playwright is approved, so UI behaviour is browser-tested) | See R-15 |
| R-08 | Performance test assertions on shared hardware could be flaky | 2 s bound is generous; file DB in `@TempDir`, 1000 notes |
| R-09 | Concurrent writes: single user assumed (CON-001); H2 file DB in embedded mode, one JVM | Acceptable; no extra locking |
| R-15 | Browser tests (replaces R-13): first-run browser download (size, time); behind a proxy or offline `mvn test` fails with an environment error, not a test failure; Playwright for Java and its Node driver unverified on JDK 26; slower `mvn test`; bundled Chromium and Firefox are Playwright builds, not branded latest stable Chrome and Firefox; external binary fetch on a work machine (no employer data involved) | 18.3: TASK-001 launch check, required-browser fail-loudly rule, channel browsers skipped and recorded, verification report lists versions run and skipped |
| R-16 | `LocalRequestFilter` rejects legitimate access via another host name, port mapping or reverse proxy | Intended; documented (A1.9, 18.4); allow-list configurable |
| R-17 | Mockito dynamic-agent warning on JDK 26 may become an error in a later JDK | Fallback in A1.5 (surefire `argLine`, or hand-written fakes) |

## 15. Requirement traceability

| Requirement | Design elements |
|---|---|
| REQ-001 | `POST /api/notes`, `NoteRequest`, `NoteService.create`, `JdbcNoteRepository.insert`, UI form (AD-04) |
| REQ-002 | `GET /api/notes`, empty-state element in UI (BR-005), AD-11; Playwright empty-state and list scenarios (A1.12) |
| REQ-003 | `GET /api/notes/{id}`, UI detail panel, 404 handling; Playwright view scenario (A1.12) |
| REQ-004 | `PUT /api/notes/{id}`, same `NoteRequest` validation, 404 handling |
| REQ-005 | `DELETE /api/notes/{id}`, `confirm()` in UI, 404 handling; Playwright delete cancel and accept scenarios |
| REQ-006 | `NoteRequest` constraints, `GlobalExceptionHandler` 400 with `fieldErrors`, DB CHECK backstop; Playwright test that the message is shown and the input kept |
| REQ-007 | H2 file DB `./data/notes-v2`, `schema.sql`, `JdbcNoteRepository`, restart test |
| REQ-008 | Single-page minimal UI, no libraries (AD-09); reported as "reviewed" (N-08), static guards are hygiene only |
| REQ-009 | Local loopback, in-process H2, five single-statement operations; timing test |
| REQ-010 | `GlobalExceptionHandler` (400/404/500), application keeps running, integration test |
| REQ-011 | Layered packages, interfaces, AD-03 and AD-06; reported as "reviewed" (N-08), package-structure guard test |
| REQ-012 | Explicit update/delete endpoints only, UI confirmation, no bulk or implicit change, DB constraints; Playwright confirm tests (BR-006) |
| REQ-013 | Plain standards-based JS (`fetch`, `confirm`); Playwright scenarios on Chromium and Firefox (Playwright builds) and `msedge`/`chrome` channels when installed, with no console or CSP errors; versions run and skipped browsers recorded (18.3). No manual checklist |
| BR-001 | Custom non-blank constraint (null/missing, AD-17) on both fields |
| BR-002 | Custom Unicode-aware non-blank constraint (AD-17), DB CHECK as a weaker backstop |
| BR-003 | `@Size(max=100/1000)`, column sizes |
| BR-004 | `GlobalExceptionHandler` 400 + message + `fieldErrors` |
| BR-005 | UI empty-state element, `GET` returns `[]`, Playwright empty-state test (static test is a guard) |
| BR-006 | UI `confirm()`, cancel sends no request; Playwright `page.onDialog` plus request counter, both branches |
| BR-007 | `NoteNotFoundException` -> 404 on GET/PUT/DELETE by id |
| BR-008 | `Note` record and table have only id, title, description |
| CON-001 | Loopback bind, single user, no concurrency features |
| CON-002 | No Spring Security, no login |
| CON-003, CON-004 | No sharing or attachment endpoints; multipart disabled |
| CON-005 | No outbound integrations |
| CON-006 | `mvn spring-boot:run`, localhost |
| CON-007 | Java 26, H2, Gson versions kept; JUnit 5.14.4 replaced by Boot-managed JUnit 6 (relaxed by the user); Playwright test dependency (user-approved); plain HTML/CSS/JS; Maven |
| CON-008 | Spring Boot 4.2.0, spike green on JDK 26.0.2 (A1.1); pom proposal A1.2; stack spike A1.5 |

## 16. Items needing human decision at Gate 2

The old list (Boot 3.5.16, `junit-bom`) is removed as stale. The current list is A1.11 as amended by section 18.10.

## 17. Addendum 1 - responses to design review (iteration 2)

Responds to `04-design-review.md` iteration 1 (approve-with-conditions: 0 Blocking, 6 Major, 9 Minor) and records three direct user decisions given after the review. No component structure changes. Where this addendum conflicts with sections 1-16, this addendum wins (the affected sections were also edited in place); Addendum 2 (section 18) wins over both. Nothing here is applied to `pom.xml` or code; the pom and code changes remain proposals for Gate 2.

### User decisions recorded (typed by the user in the main session, after design review 1)

1. Spring Boot 4.x is chosen. CON-007 is relaxed for this: Boot-managed versions are acceptable, in particular JUnit 6 replaces JUnit 5.14.4. Java release stays 26. (User approved; this resolves F-01 as a decision, not the underlying risk.)
2. Deleting the old implementation, tests and UI and updating code as required: yes. Deletion is still planned as its own task and commit.
3. All tests automated, no manual tests. The manual browser checklist is removed (see A1.12).

Still undecided by the user, kept as recommendations for Gate 2: Gson (keep unused), Host filter and CSP (recommended), UTF-16 counting with untrimmed storage (recommended), (the browser automation item was decided afterwards, section 18.1).

### Changelog

| Finding or decision | Response | Where |
|---|---|---|
| F-01 and user decision 1 | Boot 4.2.0 chosen after a re-run spike on JDK 26.0.2; "Verified" wording replaced by observed facts; CON-007 relaxation recorded as user-approved; residual risk stated | A1.1; sections 3, 12.1, 12.2, 13, 14, 15 edited |
| F-02 | Pom proposal completed on the Boot parent (`-parameters`, repackage, run, smoke task); explicit `@PathVariable` names | A1.2 |
| F-03 | Test datasource isolation and guard test | A1.3 |
| F-04 | Host filter, CSP, nosniff, no-store, no inline JS; recommended, risk acceptance as the alternative | A1.4 |
| F-05 | Stack spike as plan task 1 with no-Mockito fallback (already partly executed, A1.1) | A1.5 |
| F-06 | `ResponseEntityExceptionHandler`; test list | A1.6 |
| F-07..F-15 | Folded in as decisions, tests or plan hints | A1.7, A1.8, A1.9 |
| User decision 3 | No manual tests; automated equivalents; browser automation flagged as a decision | A1.12; sections 11, 14, 15 edited |
| Gate 2 list | Consolidated with recommendations | A1.11 |

### A1.1 Boot version: Spring Boot 4.2.0 on JDK 26 (F-01, user decision 1)

Selected: Spring Boot 4.2.0 (the current GA seen in Maven Central metadata), with 4.1.3 as the alternative if the user prefers the earlier minor. Spring Boot 3.5.16 is no longer proposed; the earlier recommendation of 3.5.16 is withdrawn. CON-007 is relaxed by the user for the JUnit version and for Boot-managed versions. Unchanged: Java release 26, H2 2.5.252 and Gson 2.15.0 (explicit versions kept in the pom).

Observed in this iteration (throwaway project in a temp directory outside the repository, JDK 26.0.2 Oracle, Maven 3.10.2, `maven.compiler.release` 26, `spring-boot-starter-parent`, `mvn clean test`):

| Boot | Tests | Result |
|---|---|---|
| 4.2.0 | `@WebMvcTest` + `@MockitoBean` (GET with `@PathVariable long id`, validation 400, wrong method 405), `@JdbcTest` with `JdbcClient` on H2 2.5.252, Bean Validation on a request record: 5 tests | BUILD SUCCESS, 0 failures, 0 errors, 0 skipped |
| 4.1.3 | same 5 tests | BUILD SUCCESS, 0 failures, 0 errors, 0 skipped |

Also observed on 4.2.0 with the same throwaway project: `mvn package` with the parent's default `repackage`, then `java -jar` started the app (Started in 1.9 s); curl returned 400 for an invalid POST, 405 for `PUT /api/notes` and 404 for an unknown path. `mvn spring-boot:run` was not run in this spike. Effective versions on 4.2.0: Spring Framework 7.1.0, Tomcat 11.0.27, Hibernate Validator 9.1.6.Final, JUnit Jupiter and platform 6.1.3, Mockito 5.24.0, Byte Buddy 1.18.17, AssertJ 3.27.7, Jackson 3.1.8 (`tools.jackson`), H2 2.5.252 and Gson 2.15.0 as explicit. Boot 4 package and starter names differ from Boot 3: starters `spring-boot-starter-webmvc`, `-webmvc-test`, `-jdbc`, `-jdbc-test`, `-validation`; test annotations in `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest` and `org.springframework.boot.jdbc.test.autoconfigure.JdbcTest`; `@MockitoBean` in `org.springframework.test.context.bean.override.mockito`.

Observed also: Mockito's dynamic agent warning ("A Java agent has been loaded dynamically ... will be disallowed by default in a future release") appears on JDK 26. It is a warning today; if a later JDK disallows it, tests need `-javaagent` configuration for Mockito in surefire `argLine`. That is a forward risk, covered by the no-Mockito fallback (A1.5). In the spike, `@NotBlank` accepted an NBSP-only string (U+00A0), confirming F-08.

Not verified (stated plainly): Spring's published JDK support matrix could not be confirmed (web search returned nothing earlier; the design reviewer saw Boot 4.2.0 as current but could not read the support table). Whether JDK 26 is inside the documented range of Boot 4.2 is therefore unconfirmed, though it is a much newer line than the 3.5 line previously evaluated. What is evidenced is a successful build, 5 spike tests and a packaged run on JDK 26.0.2 in this environment only. The real application tests (A1.5) re-verify the full stack with the real pom. Residual risk R-01 is changed to: Boot 4.2 on JDK 26 officially unconfirmed, evidence is the spike and the plan's TASK-001 (Medium to Low). The old Boot 3.5 risks (out of OSS support, JUnit 5 incompatibility) no longer apply.

### A1.2 Completed pom proposal (F-02), still proposal only

Pom approach: use `spring-boot-starter-parent` 4.2.0 as the parent (spike-tested). Because JUnit is no longer overridden, no `junit-bom` override is needed, and the parent supplies the defaults the review was concerned about: `-parameters`, the `repackage` execution of `spring-boot-maven-plugin`, plugin versions and resource handling. This restructures the pom (adds a `<parent>`); it needs Gate 2 approval, including removal of the explicit `junit-jupiter` 5.14.4 dependency (replaced by `spring-boot-starter-test`-family JUnit 6).

Proposed changes to `pom.xml` (not applied):
1. Add `<parent>` `org.springframework.boot:spring-boot-starter-parent:4.2.0` with an empty `<relativePath/>`.
2. Keep `<maven.compiler.release>26</maven.compiler.release>` and `project.build.sourceEncoding`. Optionally keep the explicit compiler 3.15.0 and surefire 3.5.4 plugin versions, or let the parent manage them (the spike used the parent's managed versions; the plan decides, with the build verified either way).
3. Dependencies: `spring-boot-starter-webmvc`, `spring-boot-starter-validation`, `spring-boot-starter-jdbc`, H2 2.5.252 (runtime, unchanged), Gson 2.15.0 (unchanged, unused), tests: `spring-boot-starter-webmvc-test` and `spring-boot-starter-jdbc-test` (test scope), and Playwright for Java 1.65.1 (test scope, explicit version, user-approved dependency, 12.2 and 18.3). Remove the explicit `junit-jupiter` 5.14.4.
4. Plugin: declare `spring-boot-maven-plugin` in `<build><plugins>` (version managed by the parent; the parent only manages the plugin and its `repackage` execution, so the declaration is what binds `repackage`). Both `mvn spring-boot:run` and `java -jar target/NoteBook-1.0-SNAPSHOT.jar` are supported; the `java -jar` start was observed in the spike (A1.1). The plan's smoke test repeats it with the real project.
5. Explicit names: every `@PathVariable`/`@RequestParam` carries an explicit name (`@PathVariable("id")`) regardless of `-parameters`.
6. Packaging smoke test (early plan task, after the stack spike): `mvn package`; `java -jar` then curl POST, GET, restart, GET (persistence); `mvn spring-boot:run` with the same curl checks. All automated as a script or as an integration test where possible; commands, exit codes and outputs recorded; anything not run is recorded as skipped. Use the Windows-safe process handling (stop only the PID started by the script).
7. Dependency check: `mvn dependency:list` and `mvn dependency:tree` confirm the effective versions listed in A1.1.

Alternative if the user prefers not to add the parent: import `spring-boot-dependencies` 4.2.0 as a BOM and replicate `-parameters` and `repackage` explicitly (the original A1.2 plan). Not recommended: the parent is simpler and tested.

### A1.3 Test isolation from the file database (F-03)

- `src/test/resources/application.properties` overrides the datasource: `spring.datasource.url=jdbc:h2:mem:${random.uuid};DB_CLOSE_DELAY=-1`, `spring.sql.init.mode=always`. This file shadows the main file on the test classpath, so each Boot test context gets a unique in-memory DB. It must repeat any main property the tests need (`spring.h2.console.enabled=false`, `server.error.whitelabel.enabled=false`, `spring.servlet.multipart.enabled=false`). Alternatives: `@SpringBootTest(properties=...)` or a shared base class; the plan picks one and applies it uniformly.
- The restart and timing tests use a file DB under `@TempDir` passed as a property, never the relative `./data` path.
- Guard test `TestIsolationTest`: asserts the active `spring.datasource.url` and the `DataSource` metadata URL start with `jdbc:h2:mem:` and contain neither `notes-v2` nor `./data`, and, as a secondary check, that `data/notes-v2.mv.db` has the same existence and last-modified time before and after the test class (18.6). The check never fails merely because a real database already exists.
- Production runs start from the project root (relative path); override per A1.9.

### A1.4 Host/Origin hardening and browser protections (F-04)

Recommended design (needs Gate 2 approval; no new dependency):

- `LocalRequestFilter` (`web` package, `OncePerRequestFilter`, ordered first):
  - Reject (400, standard `ApiError` body) any request whose `Host` is not `127.0.0.1:<port>` or `localhost:<port>`. The allowed list is configurable (`notes.allowed-hosts`, default those two). This counters DNS rebinding. The complete rules (missing Host, port, case, IPv6, Origin `null`, who writes the error body, tests) are in 18.4 and win over this bullet.
  - Set `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'`, `X-Content-Type-Options: nosniff` on all responses, and `Cache-Control: no-store` on `/api/**`.
  - For state-changing methods, an `Origin` header, if present, must match an allowed host; an absent `Origin` is allowed (same-origin and curl).
- UI constraint: no inline `<script>`, no `onclick=`, no inline `style=`; `app.js` and `style.css` are static files and handlers use `addEventListener`.
- Automated tests: allowed Hosts pass (`127.0.0.1:8080`, `localhost:8080`); Host `evil.example` returns 400 in the error shape on `/` and `/api/notes`; hostile `Origin` on POST is rejected; CSP and nosniff present on `/` and `/api/notes`; `no-store` on `/api/notes`; `/h2-console` returns 404; a static test asserts `index.html` has no `onclick=` or inline script.
- Alternative for the user: do not build the filter and record acceptance of the DNS-rebinding risk (R-10). Cost of the recommended option: one small class plus tests. R-06 is replaced by this item; the optional CSP wording in section 9 is superseded.

### A1.5 Stack spike as the first plan task (F-05)

A throwaway spike was run in iteration 2 (A1.1: `@WebMvcTest`, `@MockitoBean`, `@JdbcTest`, `JdbcClient`, Bean Validation, all green on 4.2.0 and 4.1.3). It is evidence, not a replacement for the real task. Plan hint: TASK-001 (before any feature code, after the user approves the pom) repeats the spike with the real approved pom and real packages: `@WebMvcTest` with `@MockitoBean`; `@JdbcTest` or plain `DataSource` with `JdbcClient` on H2 2.5.252; Bean Validation on the request record; `ResponseEntityExceptionHandler` mapping of 405/404 (A1.6; this was not covered in the throwaway spike); the explicit-name `@PathVariable`; scalar-coercion behaviour of the Jackson 3 mapper (A1.7, F-13); and `mvn dependency:tree`. Addendum 2 adds a Playwright launch check on JDK 26 (headless Chromium, Firefox and `msedge`; one assertion each against a RANDOM_PORT Spring test) and a `dependency:tree` check of the Gson and SLF4J interactions (18.3).

Pass criterion: all spike tests green with actual output recorded. Fallback if Mockito or Byte Buddy fails on this JDK or a later JDK disallows dynamic agents: add the Mockito agent via surefire `argLine` (a surefire configuration change, needs approval), otherwise drop Mockito: hand-written fakes for `NoteService`, and an in-memory `NoteRepository` implementation in unit and web-slice tests (section 11 already allows "a fake or Mockito"). If the `@WebMvcTest` slice itself fails, use `@SpringBootTest` + `MockMvc`. Failed or skipped spike items are recorded and the plan adjusted before feature tasks.

### A1.6 Exception handling that does not turn framework errors into 500 (F-06)

`GlobalExceptionHandler extends ResponseEntityExceptionHandler` (`@RestControllerAdvice`):

- Override `handleExceptionInternal` so every Spring MVC exception returns the `ApiError` body with its own status: 405 for `HttpRequestMethodNotSupportedException`, 404 for `NoResourceFoundException`/`NoHandlerFoundException`, 406 for `HttpMediaTypeNotAcceptableException`, 400 for `HttpMessageNotReadableException`, `MethodArgumentNotValidException` (and the Spring 7 `HandlerMethodValidationException`), `MissingServletRequestParameterException`, `TypeMismatchException`/`MethodArgumentTypeMismatchException`. The exact exception set under Spring Framework 7.1 is confirmed in TASK-001.
- `HttpMediaTypeNotSupportedException` (415) is mapped to 400 deliberately (AD-05, BR-004 uniformity). This deviates from HTTP semantics and is intentional.
- `@ExceptionHandler(NoteNotFoundException)` returns 404; the final `@ExceptionHandler(Exception)` returns 500 with a generic body, details logged only. The base class handles Spring MVC exceptions first, so the catch-all cannot swallow them.
- Unreadable JSON gets a fixed generic message ("Request body is missing or not valid JSON"); parser detail is never echoed.
- Tests: `POST /api/notes/1` returns 405; `PATCH /api/notes` returns 405; `GET /api/unknown` returns 404; `GET /unknown.png` returns 404 in the error shape; `GET /api/notes` with `Accept: application/xml` returns 406 in the error shape; malformed JSON returns 400 with the generic message; wrong `Content-Type` returns 400; non-numeric id returns 400; an unexpected runtime exception from a stubbed service returns 500 with a generic body and no internal detail; after each of these a valid request succeeds.

### A1.7 Minor findings folded in (F-07..F-14)

| Finding | Design note or decision |
|---|---|
| F-07 deletion | User approved deletion and updating code (decision 2). It is still its own plan task and commit, reviewable and revertible. Host/Origin and security-header ideas are ported via A1.4. The task confirms `./data/` is git-ignored. The old `./data/notebook` is left untouched on disk; the user has not said whether it holds data, so the plan lists a one-line question to the user (no migration in scope). |
| F-08 whitespace | Keep untrimmed storage (AD-12); leading and trailing whitespace counts toward 100/1000. `@NotBlank` accepts an NBSP-only value (observed in the spike). Recommendation: a small custom non-blank constraint that treats Unicode space separators (including NBSP) as blank; the plan verifies the exact check, since `String.strip()` follows `Character.isWhitespace` and also excludes NBSP. The DB CHECK is a weaker backstop and is not relied on for BR-002. Boundary tests: 100 characters plus a trailing space rejected; tab-only, newline-only and NBSP-only rejected (if the custom constraint is approved, otherwise documented as accepted); exactly 100 and 1000 accepted. |
| F-09 characters | Length is measured in UTF-16 code units (documented; HTML `maxlength` agrees). Non-BMP characters count as 2. One boundary test with a supplementary character. Code-point counting only if the user asks. |
| F-10 precedence | AD-13: invalid body to a missing id returns 400 (validation first); valid body to a missing id returns 404. Non-numeric or out-of-`long`-range id returns 400; 0 and negative ids return 404. Added to the API table and tests. 415 mapped to 400 is intentional. |
| F-11 Gson | Keep unused (Jackson 3 is Boot 4's default mapper), flagged in the changelog as a removal candidate; mapper not switched. Gate 2 item. |
| F-12 performance | Timing test runs on a file DB in `@TempDir` seeded with 1000 notes, 2000 ms bound per operation. The list is unpaged by design (single user, personal scale); documented. |
| F-13 input | (a) Strict strings: `{"title":123}` must return 400; Jackson 3 coercion defaults are confirmed in TASK-001 and a test pins the behaviour; if the default coerces, disable scalar coercion via the Boot Jackson customizer. (b) Generic unreadable-JSON message (A1.6). (c) Body size: low risk on loopback; a size limit is optional and deferred to the plan unless the user wants it. (d) A test proves Java validation fires before any DB CHECK (blank or oversize input never yields 500). |
| F-14 UI | (a) The static `confirm(` test is weak evidence of BR-006; with no manual tests, it is replaced as evidence by the Playwright dialog and request-counter test (A1.12); the static test stays as a guard. (b) Disable Save while a request is in flight. (c) Empty state only after a successful empty list, not while loading or on error. (d) Give the user `http://127.0.0.1:8080/`. |

### A1.8 F-15 maintainability items

- `@Transactional` only where more than one statement runs.
- `NoteNotFoundException` lives in package `service` (section 5 amended: not `model`).
- Plan runs both `mvn dependency:list` and `mvn dependency:tree` (A1.2 item 7).
- Port 8080 in use: startup fails with "Port 8080 was already in use"; override with `--server.port=<n>`.

### A1.9 Running notes

- Start from the project root so `./data/notes-v2` resolves there. Override with `--spring.datasource.url=jdbc:h2:file:<absolute path>`. H2 embedded mode allows one process, so stop the app before using the same file otherwise.
- Port override `--server.port=<n>`; the Host filter follows the actual port.
- Access URL `http://127.0.0.1:8080/` (server listens on IPv4 loopback only; `localhost` may resolve to `::1`).

### A1.10 New decisions and risks

| ID | Decision or risk | Source |
|---|---|---|
| AD-02 (revised) | Spring Boot 4.2.0 via `spring-boot-starter-parent`; JUnit 6 and other Boot-managed versions accepted; H2 2.5.252 and Gson 2.15.0 kept explicit; CON-007 relaxation user-approved | User decision 1 |
| AD-13 | 400 before 404 for an invalid body to a missing id; id parsing and range rules | F-10 |
| AD-14 | `GlobalExceptionHandler extends ResponseEntityExceptionHandler` | F-06 |
| AD-15 | Test datasource isolated by `src/test/resources/application.properties` plus guard test | F-03 |
| AD-16 | `LocalRequestFilter` (Host/Origin check, CSP, nosniff, no-store), no inline JS (needs Gate 2 approval) | F-04 |
| AD-17 | Unicode-aware blank check, UTF-16 length counting, untrimmed storage, documented (needs Gate 2 confirmation) | F-08, F-09 |
| AD-18 | Fully automated test strategy; no manual tests (A1.12) | User decision 3 |
| R-01 (revised) | Boot 4.2 on JDK 26: official support unconfirmed; spike green on 4.2.0 and 4.1.3; real stack re-verified in TASK-001; Mockito dynamic-agent warning is a forward risk | F-01, F-05 |
| R-10 | DNS rebinding against the local app if AD-16 is declined | F-04 |
| R-11 | Untested parts of the stack (exception handler mapping, Jackson 3 coercion, Hibernate Validator 9 behaviour on real classes) until TASK-001 passes | F-05 |
| R-12 | Tests polluting production data (mitigated by AD-15) | F-03 |
| R-13 | Superseded by R-15 (Playwright approved by the user, section 14 and 18.3) | User decision 4 |
| R-14 | Boot 4 and Spring 7 / Jackson 3 / Tomcat 11 are newer than most documentation; API names differ from Boot 3 | A1.1 |

Retired: the Boot 3.5 wording of R-01 (support, JUnit 5), R-02 (junit-bom ordering), R-06 and R-07 (manual checklist).

Traceability additions: REQ-010 maps to the A1.6 tests; REQ-006 and BR-001..004 to A1.6 and A1.7; REQ-007 and REQ-009 to A1.3 and A1.7 (F-12); CON-001/CON-002 hardening to A1.4; CON-007 (relaxed) and CON-008 to A1.1, A1.2, A1.5; REQ-008, REQ-013, BR-005, BR-006 to A1.12.

### A1.11 Items for human decision at Gate 2 (updated in Addendum 2; final list in 18.10)

Decided by the user already (recorded, not for re-decision): Spring Boot 4.x with JUnit 6, CON-007 relaxed, Java 26 kept; deleting and updating old code; no manual tests; Playwright for Java as a test-scope dependency with its browser download ("use playwright and continue").

Open: the eight items of 18.10 (Boot 4.2.0 or 4.1.3 and R-01; approval of the actual pom change including the explicit Playwright version; old data; Gson; AD-16; AD-17; strict scalars; browser set and failure policy).

### A1.12 Fully automated testing, no manual tests (user decisions 3 and 4; rewritten in Addendum 2)

The manual browser checklist is removed. Every requirement is evidenced by an automated test run by `mvn test` (plus the packaging smoke test as a script), with real output recorded in the verification artifact. Playwright for Java is approved (18.3), so UI behaviour is executed in real browsers.

| Requirement | Automated evidence | Level |
|---|---|---|
| REQ-001, REQ-004, REQ-007, REQ-009, REQ-010, BR-001..BR-004, BR-007, BR-008 | `@SpringBootTest(RANDOM_PORT)` with the JDK `HttpClient` plus MockMvc tests (create, list, view, update, delete, errors, recovery); `@TempDir` restart test; file-DB timing test | API |
| BR-005, REQ-002 | Browser: empty state visible after a successful empty list and not while loading or on error; list shows created notes. `GET /api/notes` returns `[]` | Browser + API |
| REQ-003 | Browser: View shows the note in the detail panel | Browser |
| BR-006, REQ-005, REQ-012 | Browser: register `page.onDialog`, assert the dialog text; on dismiss, a request counter (`page.onRequest`, method DELETE on `/api/notes/`) stays at 0 and the note is still listed; on accept the counter is 1 and the note is gone. Static `confirm(` assertion is a guard only | Browser |
| REQ-006 (message shown to the user, input kept on 400), BR-004 | Browser: submit blank and over-length values, assert the alert text names the field and the form keeps the typed values | Browser + API |
| REQ-013 | Browser: the same scenario on Chromium and Firefox (Playwright builds, required) and on channel `msedge` (and `chrome` if wanted; skipped and recorded if absent), asserting no `console` error, no `pageerror` and no failed request (CSP violations surface as console errors) | Browser |
| REQ-008, REQ-011 | Reported as "reviewed" (code review plus static guards: no external script or CSS URL, no `innerHTML`, no inline handlers; package-structure test that `web` does not touch `persistence`). Not reported as "tested" | Review |

Rules for the browser tests (details in 18.3): `@SpringBootTest(webEnvironment = RANDOM_PORT)`, base URL `http://127.0.0.1:<port>/`; web-first locators and assertions, no sleeps; one `Playwright` and `Browser` per test class, a fresh `BrowserContext` per test; state reset through the API and unique titles; tagged `@Tag("browser")`; Chromium and Firefox never silently skip.

## 18. Addendum 2 - errata and Playwright (iteration 3 of the architecture)

Responds to `04-design-review.md` section 10 (design review iteration 2: approve-with-conditions, 0 Blocking, 1 Major N-01, 7 Minor N-02 to N-08) and records two further direct user decisions. No component structure changes; one test dependency is added. Where this addendum conflicts with anything earlier in this document, this addendum wins. Nothing here is applied to `pom.xml` or code. The review artifact and `state.json` are not edited by the architect.

### 18.1 User decisions recorded (typed by the user in the main session)

1. After design review 1: "boot 4, yes, update the code if required, keep all automation test no manual". Decided: Spring Boot 4.x with JUnit 6 and CON-007 relaxed; Java release stays 26; deleting and updating the old code approved; no manual tests.
2. After design review 2: "use playwright and continue". Decided: a Playwright for Java test-scope dependency, including its browser download, is approved.

Recorded as decided (moved out of the open Gate 2 list, A1.11 and 18.10). Still open: the user must approve the actual `pom.xml` change at Gate 2, including the explicit Playwright version (18.3). Approval of the dependency in principle is not approval of a specific version or of the edited pom.

### 18.2 Changelog

| Item | Response | Where |
|---|---|---|
| N-01 (Major) Playwright not reflected | Playwright added to the stack, pom proposal, test architecture, A1.2, A1.5, A1.11, A1.12, risks (R-15 replaces R-13), traceability; browser set and failure policy defined | sections 3, 11, 12.2, 13 (AD-19), 14, 15; A1.2, A1.5, A1.10, A1.11, A1.12; 18.3 |
| N-02 Stale text (10.2 items 1 to 10) | Cleared or corrected in place | 18.8 |
| N-03 LocalRequestFilter gaps | Specified | 18.4 |
| N-04 `ErrorResponse` clash, 415 override | Renamed to `ApiError` everywhere; override approach stated | 18.5; sections 5, 10, 13 (AD-05, AD-20); A1.4, A1.6 |
| N-05 Playwright version and JDK 26 launch | Version 1.65.1 chosen; launch check added to TASK-001 content | 18.3, A1.5 |
| N-06 Data-file guard misleads | Guard rewritten | 18.6; A1.3 |
| N-07 CON-007, CON-008 wording | Updated in `01-requirements.md` and the root `requirements.md` (notes only); `state.json` is for the orchestrator | 18.9 |
| N-08 REQ-008 and REQ-011 as "tested" | Reported as "reviewed" | 18.7; sections 11, 15; A1.12 |
| Conditions 10.7 | Carried into 18.10 and the planner notes | 18.10 |

### 18.3 Playwright for Java (user decision 2)

Dependency (test scope, user-approved; the pom edit is for Gate 2):

```xml
<dependency>
  <groupId>com.microsoft.playwright</groupId>
  <artifactId>playwright</artifactId>
  <version>1.65.1</version>
  <scope>test</scope>
</dependency>
```

Version evidence, stated plainly:
- Checked on Maven Central on 2026-12-10: `com/microsoft/playwright/playwright` lists versions up to 1.65.2; `playwright-1.65.1.pom` returns HTTP 200 with last-modified 2026-11-19. 1.65.2 (2026-12-01) is the newest patch. 1.65.1 is chosen as the older patch of the current minor; the plan may use 1.65.2 instead if TASK-001 passes with it. Either way the version is explicit.
- Not present in `~/.m2` (no Playwright artifact there), and not managed by the Spring Boot BOM, so the version must be declared.
- The local Playwright browser cache (`%LOCALAPPDATA%\ms-playwright`) holds `chromium-1243`, `firefox-1543` and `webkit-2359` from an earlier Playwright version. I did not verify which Playwright Java version those revisions match, so a fresh download on first run must be expected.
- Not verified: Playwright for Java and its bundled Node driver on JDK 26 (TASK-001). The Playwright pom lists `gson`, `jspecify`, `Java-WebSocket`, `slf4j-simple`, `driver` and `driver-bundle` among its dependencies; I did not check their scopes. TASK-001 runs `mvn dependency:tree` to confirm that the project's explicit Gson 2.15.0 wins and that a second SLF4J binding (`slf4j-simple`) does not clash with Boot's Logback; if it does, the fix is an exclusion on that transitive dependency (a pom detail for the plan, covered by the same Gate 2 approval).

Browser set and launch (headless, no sleeps):

| Browser | Launch | Policy |
|---|---|---|
| Chromium (Playwright build) | `playwright.chromium().launch()` | Required. A launch failure fails the test loudly (never skipped) |
| Firefox (Playwright build) | `playwright.firefox().launch()` | Required. Same |
| Microsoft Edge (installed) | `playwright.chromium().launch(new BrowserType.LaunchOptions().setChannel("msedge"))` | Optional. If the channel is not installed, the test is skipped through JUnit `Assumptions` and the skip is recorded with its reason |
| Google Chrome (installed) | same with `setChannel("chrome")` | Optional, same skip rule |

- Chromium and Firefox are builds tied to the Playwright version. The Firefox is a patched build and the Chromium is not branded Chrome. They are not "latest stable Chrome and Firefox". Edge and Chrome through channels are the branded stable builds when installed. The verification report must state this. Whether this browser set is enough for REQ-013 is part of the open Gate 2 item 8 (recommendation: yes).
- First run: Playwright downloads browsers from Playwright's CDN into the Playwright cache (or `PLAYWRIGHT_BROWSERS_PATH`). Cost: size and time once. Offline or behind a proxy, `mvn test` fails with an environment error, which is a failure, not a pass or a skip. It is an external binary fetch on a work machine; no employer data is sent, and the verification report states it.
- TASK-001 (before feature code, after the pom is approved): launch each browser headless against a `RANDOM_PORT` Spring test and run one assertion (page title or element present); record the browser name and `browser.version()`; run `mvn dependency:tree` for Gson and SLF4J.
- Tagging: every UI test class carries `@Tag("browser")` and runs in the default `mvn test` (no profile, no surefire change). The browser test count is reported separately from the command line with `-Dgroups=browser` (and `-DexcludedGroups=browser` for the fast path); neither needs a pom change. A separate Maven profile or surefire grouping would be a build change needing approval and is not proposed.
- Structure: `@SpringBootTest(webEnvironment = RANDOM_PORT)`, base URL `http://127.0.0.1:<local port>/` (not `localhost`, A1.9); the `Host` check uses the actual local port (18.4), with a dedicated test, because under `RANDOM_PORT` the `server.port` property is not the real port. One `Playwright` and `Browser` per class (`@BeforeAll`, `@AfterAll`), a fresh `BrowserContext` per test, state reset through the API, unique titles, web-first locators and assertions (`PlaywrightAssertions.assertThat(locator)`), no sleeps. The same scenarios are run per browser through a parameterised source.
- Scenarios (each maps to A1.12): S1 empty state on a clean list; S2 create a valid note and see it listed; S3 submit invalid values, see the field message in the alert area, typed input kept; S4 view shows the detail panel; S5 edit changes the listed note; S6 delete with `page.onDialog` dismissed (counter 0, note still listed) and accepted (counter 1, note gone, dialog text asserted); S7 a note deleted elsewhere returns 404 on view, message shown and list refreshed; S8 no `console` error, no `pageerror` and no failed request during S1 to S7 (a CSP violation appears as a console error); S9 double-clicking Save creates one note (F-14b).
- Cost: seconds per scenario per browser; keep to the scenarios above.
- Reporting: the verification report lists the browsers actually run with exact versions and the Playwright version, the browsers skipped with the reason, the separate browser test count, and states that Chromium and Firefox are Playwright builds and that browsers were downloaded.

### 18.4 `LocalRequestFilter` rules (N-03; extends A1.4)

- Ordering and scope: first in the chain (highest precedence), all paths. Sets `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'` and `X-Content-Type-Options: nosniff` on every response, and `Cache-Control: no-store` on `/api/**`, before the rest of the chain runs, so 400, 404 and 500 responses produced later also carry them.
- Allow-list: `notes.allowed-hosts`, host names without port, default `127.0.0.1` and `localhost`. `[::1]` is not in the default list (the server listens on IPv4 loopback only, A1.9) but can be added; the parser handles the bracketed IPv6 form and does not split on the colons inside the brackets.
- Host header: a missing `Host` is rejected. Parse host and optional port. The host comparison is case-insensitive (`LOCALHOST:8080` passes). Only exact allow-list entries match (a trailing dot or a suffix match is rejected). A `Host` without a port is treated as the default port 80 and passes only when the local port is 80. The port must equal the actual local port from `request.getLocalPort()`, never the `server.port` property (which is 0 under `RANDOM_PORT` and changes with `--server.port`).
- Origin header: on every method other than GET, HEAD and OPTIONS, if `Origin` is present it must be an `http` origin whose host is in the allow-list and whose port equals the local port. `Origin: null` is rejected. More than one `Origin` value is rejected. An absent `Origin` is allowed (same-origin browser navigation, curl).
- Rejection: status 400. A servlet filter exception does not reach `GlobalExceptionHandler`, so the filter writes the `ApiError` JSON itself (`status` 400, `error` "Bad Request", `message` "Request rejected: unexpected Host or Origin header", empty `fieldErrors`), with `Content-Type: application/json` and the same security headers, and does not continue the chain. The message never echoes the offending header value.
- Tests (MockMvc; the JDK `HttpClient` treats `Host` as a restricted header and cannot set a hostile one): MockMvc sends no `Host` unless set, so every case sets `Host` and the local port explicitly (`.header("Host", ...)` and `request.setLocalPort(...)`). Cases: allowed `127.0.0.1:8080` and `localhost:8080`; `LOCALHOST:8080` passes; `evil.example`, missing `Host`, `127.0.0.1` without a port, `127.0.0.1:9999` (port mismatch), `[::1]:8080` (default list) all return 400 in the `ApiError` shape on `/` and `/api/notes`; `Origin: null`, `http://evil.example` and `http://127.0.0.1:9999` on POST rejected, `http://127.0.0.1:8080` accepted; 404 and 400 responses carry CSP and nosniff; `no-store` on `/api/notes`. One `RANDOM_PORT` test with the JDK `HttpClient` against `127.0.0.1:<port>` succeeds (proves the port comes from the real local port). TASK-001 confirms that a `@WebMvcTest` slice picks up the `Filter` bean (otherwise the filter tests use `@SpringBootTest` + MockMvc).
- Side effect (R-16): access through a machine name, another port mapping or a reverse proxy returns 400. Intended and documented.

### 18.5 `ApiError` naming and the 415-to-400 override (N-04)

- The error record is `ApiError` in package `web`. `ErrorResponse` was renamed everywhere in this document because `org.springframework.web.ErrorResponse` is the Spring interface that Spring MVC exceptions implement and that `ResponseEntityExceptionHandler` works with.
- `handleExceptionInternal` is overridden to build the `ApiError` from the status it receives. Because the base class routes each exception to its own protected method before reaching `handleExceptionInternal`, the 415 case needs its own override: override `handleHttpMediaTypeNotSupported` and delegate to `handleExceptionInternal` with status 400 (`HttpStatus.BAD_REQUEST`) and fresh empty headers (so no `Accept` header from the 415 default is sent). Likewise `handleMethodArgumentNotValid` is overridden to fill `fieldErrors`, since `handleExceptionInternal` alone has no field detail. The exact method names and signatures under Spring Framework 7.1 are confirmed in TASK-001; if a signature differs, the equivalent override or a status change inside `handleExceptionInternal` is used. Test: wrong `Content-Type` returns 400 with the `ApiError` shape and no `Accept` response header.

### 18.6 Data-file guard test (N-06)

The primary assertion in `TestIsolationTest` is on configuration only: the `spring.datasource.url` property and the `DataSource` metadata URL (`Connection.getMetaData().getURL()`) start with `jdbc:h2:mem:` and contain neither `notes-v2` nor `./data`. The secondary check records, before the test class, whether `data/notes-v2.mv.db` exists and its last-modified time, and compares after the class; it passes if unchanged, whether or not a real database already exists. The earlier "no new `data/notes-v2*` file" wording is withdrawn.

### 18.7 REQ-008 and REQ-011 reporting (N-08)

Their acceptance is qualitative. The verification report lists them as "reviewed" (code review plus static guards) and never as "tested" or "passed". No design change.

### 18.8 Stale text resolution (design review 10.2)

| # | Stale item | Resolution |
|---|---|---|
| 1 | 12.1 and 12.2 held the Boot 3.5.16 table and `junit-bom` XML | Collapsed to pointers to A1.1 and A1.2; 12.2 now summarises the Boot 4.2.0 proposal plus Playwright |
| 2 | Section 16 old decision list | Replaced by a pointer to A1.11 and 18.10 |
| 3 | Section 11 Performance row vs A1.7 | Row now says file DB in `@TempDir`, 1000 notes; R-08 aligned |
| 4 | Section 11 Static UI row, R-13, A1.12, A1.11 decision 8 | Browser row added, R-13 replaced by R-15, A1.12 rewritten, decision moved to "decided" |
| 5 | A1.12 "`controller` does not touch `persistence`" | Now "`web` does not touch `persistence`" (there is no `controller` package) |
| 6 | `@NotBlank` in sections 5, 7.2, 15 vs AD-17 | All three now reference the custom Unicode-aware non-blank constraint (AD-17) |
| 7 | `NoteNotFoundException` location "`service` (or `model`...)" | Section 5 row now says `service` |
| 8 | 12.3 and R-03 "needs approval at Gate 2" | Now "approved by the user (decision 2)" |
| 9 | AD-08 offered a Boot 3 property name | Property removed from AD-08 |
| 10 | Section 9 claim that Spring sets nosniff by default | Claim removed; `LocalRequestFilter` sets the header |

### 18.9 Requirements wording (N-07)

CON-007 and CON-008 in `docs/runs/20261210-140013/01-requirements.md` and in the root `requirements.md` gained a dated note recording the two user decisions (Boot 4 and JUnit 6 relaxation of "keep the JUnit version"; Playwright test dependency). Nothing else in those files was changed. `state.json` (which still carries the old wording and shows `design_review: 0`) is orchestrator bookkeeping and was not touched.

### 18.10 Items for human decision at Gate 2 (final list)

Decided by the user (recorded, do not re-ask): Spring Boot 4.x with JUnit 6, CON-007 relaxed, Java 26; deletion and updating of old code; no manual tests; Playwright test-scope dependency with browser download.

Open:

| # | Decision | Recommendation |
|---|---|---|
| 1 | Boot 4.2.0 or 4.1.3, and acceptance that official JDK 26 support is unconfirmed (R-01) | 4.2.0, risk recorded |
| 2 | Approve the actual pom change: Boot parent, new starters, removal of explicit JUnit 5.14.4, declared `spring-boot-maven-plugin`, Playwright 1.65.1 (or 1.65.2) with an explicit version, and keep or drop the explicit compiler 3.15.0 and surefire 3.5.4 | Approve |
| 3 | Old `./data/notebook`: any notes to keep; approve `./data/notes-v2` and no migration (R-04) | Approve new path; user answers the data question |
| 4 | Gson: keep unused, use, or remove | Keep unused, flag for later removal |
| 5 | AD-16: `LocalRequestFilter`, CSP, nosniff, no-store, no inline JS (rules in 18.4), or accept R-10 | Approve the hardening |
| 6 | AD-17: UTF-16 length, untrimmed storage, custom Unicode-aware non-blank constraint, or default `@NotBlank` | Accept as designed |
| 7 | Strict JSON scalars; optional body-size limit; Mockito `argLine` only if TASK-001 needs it | Approve strict scalars; others only if needed |
| 8 | Browser set and failure policy: Chromium and Firefox required, Edge and Chrome by channel skip-if-absent, UI tests tagged and in default `mvn test` (recommended), versus all browsers required or a separate profile (needs surefire change approval) | Recommended policy |

Notes for the planner (design review 10.7): treat Addendum 1 and 2 as authoritative and open the plan with a resolution table for the stale items (18.8 already provides it); TASK-001 covers the real pom, `@WebMvcTest`, `@JdbcTest`, Bean Validation, exception mapping including 415 and 405, Jackson 3 scalar coercion, `mvn dependency:tree`, and the headless Playwright launch of Chromium, Firefox and `msedge` on JDK 26; browser tasks stay blocked until the pom change with the Playwright version is approved at Gate 2; the verification report lists browsers run with versions, browsers skipped, and states that Chromium and Firefox are Playwright builds.

### 18.11 Traceability additions

REQ-002, REQ-003, REQ-005, REQ-006 (UI), REQ-012, REQ-013, BR-005, BR-006: Playwright scenarios S1 to S9 (18.3, A1.12). CON-001 hardening: 18.4. BR-004 and REQ-010: 18.5. REQ-007 and R-12: 18.6. REQ-008 and REQ-011: 18.7. CON-007 and CON-008 (relaxed by the user): 18.1, 18.9.


## Approval

- Status: iteration 3 submitted (Addendum 1 and Addendum 2), not approved. Gate 2 is pending; the user approves the architecture, the plan and the actual pom.xml change.

## Addendum: duplicate-safe create and title-only list (run 20261215-023242)

Source: `docs/runs/20261215-023242/03-architecture.md` (iteration 2), reviewed in `04-design-review.md`. This addendum supersedes the earlier statements above that idempotency was removed.

- Optional `Idempotency-Key` header on `POST /api/notes` (1 to 64 characters of A-Z a-z 0-9 _ -). A first create returns 201; the same key with the same content returns 200 with the original note; the same key with different content returns 409 (standard error shape); a malformed or blank key returns 400. The body is validated before the key is used. A request without the header behaves as before.
- New table `create_request` (key, note id, SHA-256 fingerprint of title and description, created time), created by `schema.sql` with `IF NOT EXISTS`. Keys expire after 24 hours (purge uses an injected `Clock`, supplied by `ClockConfig`) and are removed with their note.
- `JdbcNoteRepository.insertIdempotent` writes note and key in one `TransactionTemplate` transaction; a primary-key violation is caught outside the failed transaction and the winning row is re-read in a second transaction. `NoteService.create(key, ...)` returns a `CreateResult` (note, created flag) so the controller can choose 201 or 200.
- UI: one key per submission, kept on network or server failure, replaced after success, cancel, 404 or 409. List shows titles only; success messages appear in `#status`. The client-side search box was removed (user decision D-4).
- Known limitation: a page reload loses the key, so a resubmit after a reload can create a second note.
