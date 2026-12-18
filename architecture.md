---
run_id: "20261218-115807"
stage: architecture
agent: architect
status: approved
gate2_approval: "user 2026-12-18 (relayed by coordinator): accept all defaults and approve"
inputs:
  - docs/runs/20261218-115807/01-requirements.md (status approved, Gate 1 passed 2026-12-18)
  - docs/runs/20261218-115807/02-analysis.md (supporting; Q-001 "enhancement" default superseded by user answer REBUILD)
  - docs/runs/20261218-115807/04-design-review.md (iteration 1, status changes_requested; findings DR-001..DR-017)
  - docs/runs/20261218-115807/state.json (read only)
  - pom.xml (read only)
  - "src/main/** and src/test/** (read-only inspection for the File Disposition table, section 16)"
  - .gitignore (read only)
iteration: 2
created: "2026-12-18"
revised: "2026-12-18"
---

# Architecture: Notes Application rebuild (run 20261218-115807)

Status: **submitted** (iteration 2) for design review. This is not approved. Architecture approval happens only at Gate 2, together with the implementation plan.

Iteration 2 answers design review iteration 1 (`04-design-review.md`). Section 17 maps every finding DR-001..DR-017 to its resolution and the sections changed.

Conventions: REQ-nnn, BR-nnn, CON-nnn, A-nnn, Q-nnn and RB-Qn refer to `01-requirements.md`. D-n are the decisions in section 13. R-n are the risks in section 14. DR-nnn are design review findings. "Existing" means what is in the repository on branch `claude-project` today (inspected read-only).

## 0. Upstream Input Check

| Artifact | Status | Schema check | Usable |
|---|---|---|---|
| `01-requirements.md` | `approved` (Gate 1, user, 2026-12-18) | Stable IDs REQ-001..REQ-034, BR-001..004, CON-001..007, A-001..007, questions with defaults, source traceability. Conforms. | Yes, authoritative |
| `02-analysis.md` | `submitted` | Supporting only. Its Q-001 default ("enhancement") and A-002 are superseded by the REBUILD answer. | Context only |
| `04-design-review.md` | `changes_requested` (iteration 1 of 3) | Findings table with IDs, severity, evidence and recommendation. Conforms. | Yes, input for this revision |

Minor upstream inconsistencies (not blocking, not changed here): `01-requirements.md` sections 11 and 13 still say Q-004..Q-013 and RB-Q1..RB-Q6 are "not addressed / still open", while the frontmatter and the section 13 approval line say they were accepted. The `requirements_analysis.notes` field in `state.json` also still says "awaiting Gate 1". This architecture treats all of these defaults as **accepted target behaviour**, as the approval line states. The design reviewer agrees (DR-015).

## 1. Overview

What is built: a rebuild of the single-user, local Notes web application (CON-001, CON-006). It is a Spring Boot web application that serves:

- a static single-page UI (HTML, CSS, plain JavaScript) for creating, listing, viewing, editing and deleting notes (REQ-001..REQ-028), and
- a JSON REST API under `/api/notes`, backed by a file-based H2 database at `./data/notes-v2` (REQ-002, REQ-006, REQ-014, REQ-020, Q-006).

The rebuild rewrites the application **in place** (RB-Q1): same Maven project, same base package `org.example.notes`, same sub-packages (`model`, `persistence`, `service`, `validation`, `web`) and the same file paths wherever a file still has a purpose. Section 16 lists every existing file under `src/main` and `src/test` with its disposition. The frontend is rebuilt as well (RB-Q2), and the tests are replaced by new REQ-traced tests (RB-Q3). The stack and `pom.xml` stay unchanged (RB-Q4). The database schema stays compatible with the existing `./data/notes-v2` file, so existing notes survive (RB-Q5). The accepted defaults Q-004..Q-013 are target behaviour (RB-Q6).

What changes compared with the existing application (behaviour level, all traced):

| Change | Reason | Trace |
|---|---|---|
| List endpoint returns `{id, title}` only, newest first | The list shows the title only. The description is shown only in the details view. | REQ-007, REQ-008, Q-002, Q-005 |
| Edit pre-fill reads the note fresh via `GET /api/notes/{id}` | The edit form shows the stored values. A note deleted in the meantime gives a defined 404 path. | REQ-012, REQ-017 |
| `Idempotency-Key` header becomes **mandatory** on create | Every create is duplicate-safe on the server. There is no unkeyed create path. | REQ-005, Q-003, D-4 |
| No key expiry purge, no `Clock` bean | Key rows are deleted together with their note (`ON DELETE CASCADE`), so the key table never holds more rows than the note table. That removes the need for time-based housekeeping. | REQ-005, REQ-032, D-5 |
| No custom strict JSON coercion | Out of the source scope. Malformed JSON is still rejected. | REQ-031, D-8 |
| Field-level validation messages shown next to each field | A message identifies each missing or blank field. | REQ-026 |
| Unsupported content type answers 415 (was mapped to 400) | Standard Spring behaviour, using the same error shape. Less custom code. | REQ-031, D-9 |
| Values made only of invisible format or control characters (for example U+200B, U+FEFF, U+0000) count as blank (iteration 2) | They look empty, so they are "only whitespace" in the sense of REQ-025 | REQ-025, BR-002, D-16 |
| Unambiguous request fingerprint encoding (iteration 2) | Different payloads can never share a fingerprint | REQ-005, D-17 |
| On a 409 create conflict the UI keeps the typed values (iteration 2) | Rejected input stays editable and a corrected submission succeeds | REQ-028, REQ-005 |

## 2. Architecture Style

**Layered monolith (one deployable Spring Boot application) with a thin static SPA client.**

```
Browser UI (static/*)  ->  web (REST controller, request DTO, error mapping, local-request filter)
                       ->  service (use cases, not-found and idempotency rules)
                       ->  persistence (repository interface + JDBC implementation)
                       ->  H2 (file DB for the app, in-memory or temp-dir DB for tests)
```

Why this style:

- It fits the scope exactly: one user, one local process, five CRUD stories (CON-001, CON-006). Microservices, messaging or an ORM would add complexity without a requirement behind them.
- It is the existing structure (package layout, Spring MVC, `JdbcClient`), so the rebuild needs no new dependency or project-structure change (CON-007, RB-Q1, RB-Q4).
- Strict layer direction (web -> service -> persistence; `model` and `validation` shared) supports the maintainability NFR (REQ-032) and lets each layer be tested in isolation (section 11).
- The UI is a static client of the same JSON API that the tests drive. Business rules live once, on the server (validation, not-found, duplicate-safe create). The UI only presents results (REQ-029, REQ-031).

Dependency rules (checked by `PackageStructureTest`, REQ-032):

- `web` may use `service`, `model`, `validation`. It must not use `persistence`.
- `service` may use `persistence`, `model`. It must not use `web`.
- `persistence` may use `model`. It must not use `service` or `web`.
- `model` and `validation` depend on no other application package.

## 3. Technology Stack

All versions are taken from the existing `pom.xml`. **No change is proposed** to `pom.xml`, the Java release, dependencies, plugins or the project structure.

| Technology | Version (as found) | Purpose | Reason |
|---|---|---|---|
| Java | `maven.compiler.release` 26 | Language level | Existing. Unchanged (CON-007, RB-Q4). |
| Apache Maven | Project build (`pom.xml`, `spring-boot-maven-plugin`) | Build, test, run | Existing (CON-007). |
| Spring Boot parent | `spring-boot-starter-parent` 4.2.0 | Dependency management, auto-configuration | Existing. |
| `spring-boot-starter-webmvc` | managed by parent | Embedded Tomcat, Spring MVC REST, static resource serving, Jackson 3 (`tools.jackson`) JSON mapping | Existing. Serves both the API and the static UI from one process (CON-001). |
| `spring-boot-starter-validation` | managed | Jakarta Bean Validation (`@Size`, custom `@NonBlankText`) | Existing. Declarative input validation (REQ-024..REQ-027). |
| `spring-boot-starter-jdbc` | managed | `JdbcClient`, `TransactionTemplate`, `spring.sql.init` for `schema.sql` | Existing. Parameterised SQL with no ORM is enough for one table pair (REQ-032). |
| H2 | 2.5.252 (runtime) | Embedded DB. File mode `./data/notes-v2` for the app, `mem:` (or a file in `@TempDir`) for tests | Existing. Same version, so the file format stays compatible (RB-Q5, Q-006). |
| gson | 2.15.0 | **Not used by any code** (the pom comment marks it as a removal candidate) | Kept as-is (RB-Q4). The rebuilt code does not use it. Removing it would be a pom change and needs separate user approval. Not proposed in this run (D-12). |
| `spring-boot-starter-webmvc-test` | managed (test) | JUnit Jupiter, AssertJ, Mockito, MockMvc, `@WebMvcTest`, `@SpringBootTest`, Spring Boot output capture | Existing test framework. |
| `spring-boot-starter-jdbc-test` | managed (test) | `@JdbcTest` slice | Existing. |
| Playwright for Java | 1.65.1 (test) | Real-browser UI tests (Playwright Chromium and Firefox builds, plus the installed Edge and Chrome through channels) | Existing. Evidence for UI REQs and REQ-034. |
| HTML5, CSS, plain JavaScript (ES2017+, no framework, no build step) | n/a | Frontend | PAR stack (CON-007). No new tooling. |

Proposed changes flagged "needs approval": **none**.

## 4. Architecture Diagram

```mermaid
flowchart LR
  subgraph Browser["Desktop browser (Chrome / Edge / Firefox) - REQ-034"]
    UI["index.html + app.js + style.css<br/>NotesUi"]
  end
  subgraph App["Spring Boot process, bound to 127.0.0.1:8080 - CON-001"]
    F["LocalRequestFilter<br/>(security hardening: Host/Origin check, security headers)"]
    S["Static resources<br/>/index.html /app.js /style.css /favicon.svg"]
    C["NoteController<br/>/api/notes"]
    V["NoteRequest + @NonBlankText/@Size<br/>(Bean Validation)"]
    E["GlobalExceptionHandler<br/>-> ApiError JSON"]
    SV["NoteService"]
    R["NoteRepository (interface)"]
    J["JdbcNoteRepository<br/>(JdbcClient, TransactionTemplate)"]
  end
  DB[("H2 file ./data/notes-v2<br/>tables: note, create_request")]

  UI -- "GET static" --> F --> S
  UI -- "fetch JSON" --> F --> C
  C -- "@Valid" --> V
  C --> SV --> R
  R -. implemented by .-> J --> DB
  C -. exceptions .-> E
  SV -. NoteNotFoundException / IdempotencyConflictException .-> E
```

Textual equivalent: the browser loads the static UI and calls the JSON API on the same origin. Every request first passes `LocalRequestFilter`. API requests reach `NoteController`, which validates the body (`NoteRequest`), then checks the `Idempotency-Key` on create, and delegates to `NoteService`. The service applies the use-case rules and calls `NoteRepository`, which `JdbcNoteRepository` implements on H2. Every exception becomes one `ApiError` JSON shape in `GlobalExceptionHandler`.

## 5. Components and Responsibilities

| Component | Responsibility | Files or packages | Trace |
|---|---|---|---|
| Application bootstrap | Starts Spring Boot, component scan of `org.example.notes` | `org.example.notes.NotesApplication` | REQ-032 |
| Configuration | Bind to `127.0.0.1:8080`, file H2 URL `jdbc:h2:file:./data/notes-v2` (unchanged), `spring.sql.init.mode=always`, H2 console off, multipart off, whitelabel off, allowed hosts. No `logging.level` override that enables framework DEBUG logging (section 9, D-18) | `src/main/resources/application.properties` | REQ-002, REQ-006, CON-001, CON-004, Q-006, RB-Q5 |
| Schema | `CREATE TABLE IF NOT EXISTS` for `note` and `create_request`. The DDL is identical to the existing file, so it is compatible with `./data/notes-v2` | `src/main/resources/schema.sql` | REQ-002, REQ-005, REQ-020, REQ-024, REQ-025, Q-004, RB-Q5 |
| Note model | Immutable record `Note(long id, String title, String description)` | `model/Note.java` | REQ-002, REQ-008, REQ-012, A-003 |
| Note summary model | Immutable record `NoteSummary(long id, String title)` for the list | `model/NoteSummary.java` (**new**) | REQ-006, REQ-007 |
| Text validation | `@NonBlankText` constraint and its validator. Null and empty fail. A value fails when every code point is "blank" by the rule in section 7 (whitespace, Unicode space separator, format character or ISO control character). The value is not trimmed | `validation/NonBlankText.java`, `validation/NonBlankTextValidator.java` | REQ-024, REQ-025, BR-001, BR-002, Q-011, D-16 |
| Request DTO | `NoteRequest(title, description)` with `@NonBlankText` and `@Size(max=100)` / `@Size(max=1000)`, plus per-field messages naming the field | `web/NoteRequest.java` | REQ-001, REQ-013, REQ-024..REQ-027, Q-004 |
| REST controller | HTTP mapping only. On create, binds the body with `@Valid @RequestBody` and the header with `@RequestHeader(required = false)`, then checks the key explicitly in the method body (section 7, "Create check order"). Chooses the status code. Has no business logic | `web/NoteController.java`, `web/InvalidIdempotencyKeyException.java` | REQ-001..REQ-028 (API side), REQ-005, REQ-027 |
| Error mapping | Maps every exception to `ApiError{status, error, message, fieldErrors[]}`. Never returns stack traces or SQL. Logs by the logging policy of section 9 (D-18): no request bodies, no note text, no database exception messages. No special mapping for database integrity violations; they surface as 500 (D-15) | `web/GlobalExceptionHandler.java`, `web/ApiError.java` | REQ-017, REQ-023, REQ-026, REQ-031 |
| Local request guard (**security hardening, no REQ**) | Sets `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, and `Cache-Control: no-store` on `/api/**`. Rejects requests whose Host, or whose Origin on unsafe methods, is not the local app (400, `ApiError`). Retained existing security control, not a feature (D-7) | `web/LocalRequestFilter.java` | CON-001; project rules `.claude/rules/security.md` and `.claude/rules/java-testing.md` ("Validate external input"). Not REQ-033 (A-005 excludes malicious actors) |
| Note service | Use cases: `create(key, title, description) -> CreateResult`, `list()`, `get(id)`, `update(id, ...)`, `delete(id)`. Raises `NoteNotFoundException` when an id is absent and `IdempotencyConflictException` when a key is reused with different content. Computes the request fingerprint with the unambiguous encoding of section 6.2 step 6 (D-17) | `service/NoteService.java`, `service/CreateResult.java`, `service/NoteNotFoundException.java`, `service/IdempotencyConflictException.java` | REQ-002, REQ-005, REQ-006, REQ-008, REQ-014, REQ-017, REQ-020, REQ-023, REQ-033 |
| Repository port | Storage contract: `insertIdempotent(key, fingerprint, title, description) -> IdempotentInsert`, `findAllSummaries()` (newest first), `findById`, `update -> boolean`, `delete -> boolean`. Not-found is reported through `Optional` or `boolean`, not exceptions | `persistence/NoteRepository.java`, `persistence/IdempotentInsert.java` | REQ-002, REQ-005, REQ-006, REQ-007, REQ-014, REQ-020 |
| JDBC repository | Parameterised SQL through `JdbcClient`. Atomic keyed insert (note row and key row in one transaction; on a duplicate key it rolls back and re-reads). `created_at` bound as UTC (section 8). `ORDER BY id DESC`. Single-statement update and delete | `persistence/JdbcNoteRepository.java` | REQ-002, REQ-005, REQ-006, REQ-007, REQ-014, REQ-020, REQ-027, REQ-030 |
| UI shell | Semantic page: create/edit form (title `input maxlength=100`, description `textarea maxlength=1000`, per-field message slots, Save, Cancel), success region (`role=status`), error region (`role=alert`), details panel, notes list, empty-state message | `static/index.html`, `static/style.css`, `static/favicon.svg` (unchanged) | REQ-001, REQ-007, REQ-008, REQ-009, REQ-011, REQ-018, REQ-026, REQ-029, REQ-034 |
| UI controller | Plain JS module (`"use strict"`, IIFE, no inline script so it is CSP-compliant). API client, rendering through `textContent` only, list/details/edit/delete flows, `window.confirm` before delete, one idempotency key per create submission, Save disabled while in flight, refresh after each change, typed values kept on every non-2xx outcome (400, 409, 5xx, network failure) | `static/app.js` | REQ-001..REQ-028 (UI side), REQ-029, REQ-031, REQ-033, REQ-034 |

No component exists without a REQ or CON trace. The local request guard is the only component traced to a constraint and the project security rules instead of a REQ; the design reviewer confirmed it as in scope as a retained security control (DR-003), subject to Gate 2 approval.

## 6. Data Flow

All API calls are same-origin `fetch` calls with JSON bodies. "Refresh" means `GET /api/notes` followed by re-rendering the list.

### 6.1 Initial load / view all (REQ-006, REQ-007, REQ-009)

1. The browser loads `/` -> filter -> `index.html`, `style.css`, `app.js`.
2. `app.js` calls `GET /api/notes` -> controller -> `service.list()` -> `repository.findAllSummaries()` -> `SELECT id, title FROM note ORDER BY id DESC`.
3. 200 with `[{id, title}, ...]`. The UI renders one list item per note (title, then View, Edit and Delete buttons).
4. An empty array shows the empty-state message and no error (REQ-009).
5. Error path: network failure or non-2xx -> the alert shows the message, the empty state stays hidden (an error is not "no notes"), and the app keeps running (REQ-031).

### 6.2 Create (REQ-001..REQ-005, REQ-024..REQ-028)

1. On page load and after each successful create, each 409 conflict, or Cancel, the UI generates a new key: `crypto.randomUUID()`, with a `getRandomValues` hex fallback. Both match `[A-Za-z0-9_-]{1,64}`.
2. The user clicks Save. If a save is already in flight, the click is ignored. Save is disabled until the response arrives (first line of defence for REQ-005).
3. `POST /api/notes`, header `Idempotency-Key: <key>`, body `{title, description}`.
4. Spring MVC resolves the arguments. The header is bound with `required = false`, so its absence never fails argument resolution. The body is parsed and Bean-validated. Parse failure -> 400 "Request body is missing or not valid JSON". Invalid body -> 400 `ApiError` with `fieldErrors` for `title` and/or `description`. Nothing is stored, and the key is not consumed (REQ-024..REQ-027). This holds whether the key is present, missing or malformed (section 7, "Create check order").
5. Controller method body, first statement: the key is `null`, empty or does not match the pattern -> `InvalidIdempotencyKeyException` -> 400 `ApiError` with the key message and empty `fieldErrors`. The service is not called, nothing is stored (D-4).
6. Service: fingerprint = lowercase hex SHA-256 over an unambiguous byte encoding (D-17): a version byte `0x01`, then for title and then description, the field length in UTF-16 code units as a 4-byte big-endian integer followed by every UTF-16 code unit of the field as 2 bytes big-endian. Because each field is length-prefixed and code units are hashed directly (no charset encoding, so lone surrogates are not replaced), two different (title, description) pairs never produce the same input bytes. Then `repository.insertIdempotent(...)`.
7. Repository, transaction 1: `INSERT note` -> `INSERT create_request(request_key, note_id, request_fingerprint, created_at = <UTC now>)`. Commit -> `created=true`.
8. Duplicate key (a retry or a concurrent double submit): the primary key violation rolls back transaction 1, including its note row. Transaction 2 re-reads `create_request JOIN note` for the key -> `created=false` with the stored fingerprint. If the winning row vanished in between (its note was deleted), the insert is tried once more. If it still fails -> `IllegalStateException` (message contains no note text) -> 500.
9. Service: `created=false` and the fingerprint differs -> `IdempotencyConflictException` -> 409. Otherwise it returns `CreateResult`.
10. Controller: `created=true` -> 201 with `Location: /api/notes/{id}` and body `Note`. `created=false` -> 200 with the stored `Note` (a replay; no second row, REQ-005).
11. UI on any 2xx: clear the form, issue a new key, show the success message "Note created." (REQ-003), refresh the list (REQ-004).
12. UI on 400: keep the typed values (REQ-028), show the field messages next to the fields and a summary in the alert (REQ-026), and show no success message (REQ-003). The key is kept (a 400 never consumes a key).
13. UI on 409: **keep the typed title and description in the form unchanged** (REQ-028), show the conflict message in the alert (for example "An earlier attempt with different values may already be saved. Check the list. Your values are still in the form."), show no success message, issue a **new** key, and refresh the list so that a note stored by the earlier attempt becomes visible. The next Save sends the kept values with the new key and succeeds with 201 (REQ-028, REQ-005).
14. UI on network failure (status 0): show "Could not reach the server.", keep the typed values and **keep** the key. A retry with the same values then returns the already stored note (200) if the first attempt reached the server (REQ-005). A retry with edited values gives 409, which step 13 handles.
15. UI on 5xx: keep the typed values and the key, show the error in the alert (REQ-028, REQ-031).
16. Deliberately creating a second note with the same content after a success uses a new key, so it is allowed (Q-003).

### 6.3 View details (REQ-008)

1. View -> `GET /api/notes/{id}` -> `service.get(id)` -> `findById`.
2. 200 -> the details panel shows the full title and description (`white-space: pre-wrap`).
3. 404 -> the alert shows "Note ... not found", the panel is hidden, and the list is refreshed (REQ-010).

### 6.4 Edit and update (REQ-011..REQ-017, REQ-024..REQ-028, REQ-033)

1. Edit -> `GET /api/notes/{id}`. 200 -> the form switches to "Edit note", pre-filled with the stored title and description (REQ-012). 404 -> alert and list refresh (REQ-017).
2. The user changes either field or both (REQ-013) and clicks Save. Save is disabled while in flight.
3. `PUT /api/notes/{id}` with body `{title, description}`. There is no idempotency key, because PUT is naturally idempotent.
4. Body validation runs during argument resolution, **before** the controller method and therefore before the existence check. Invalid -> 400 with `fieldErrors`. No SQL runs, so the stored note is unchanged (REQ-027, BR-004).
5. Service: `repository.update(...)` runs one `UPDATE ... WHERE id = :id`. 0 rows -> `NoteNotFoundException` -> 404, and nothing changes (REQ-017). 1 row -> 200 with the updated `Note` (REQ-014).
6. UI on 200: reset the form to "New note", show "Note updated." (REQ-015), refresh the list (REQ-016). If the details panel shows this note, re-render it with the new values (REQ-010).
7. UI on 400, 5xx or network failure: keep the values and show the messages (REQ-026, REQ-028).
8. UI on 404: show the error, reset the form, refresh the list (REQ-017).
9. Cancel in edit mode discards the edits locally and saves nothing (REQ-033, Q-013: no extra confirmation).

### 6.5 Delete (REQ-018..REQ-023, REQ-033)

1. Delete -> `window.confirm("Delete this note?")` (REQ-019, BR-003).
2. Cancel -> no request is sent and the note stays unchanged (REQ-021).
3. Confirm -> `DELETE /api/notes/{id}` -> `repository.delete(id)` runs one `DELETE FROM note WHERE id = :id`. Its `create_request` row is removed by `ON DELETE CASCADE`.
4. 1 row -> 204. The UI shows "Note deleted." (REQ-022), hides the details if they show this note, resets the form if it is editing this note, and refreshes the list (REQ-020, REQ-010).
5. 0 rows -> 404. The UI shows the error and refreshes the list. No other data changes (REQ-023).

### 6.6 Cross-cutting error paths (REQ-031)

- Malformed JSON, missing body, or a wrong JSON type for a field (for example `title: []`) -> 400 `ApiError` "Request body is missing or not valid JSON". Not logged (D-18).
- Non-numeric path id -> 400. An id that does not exist (including 0 or negative) -> 404.
- Unknown `/api/...` path -> 404 `ApiError`. Wrong method -> 405 `ApiError`. Wrong content type -> 415 `ApiError`.
- Any unexpected exception, including a database integrity violation that escaped validation -> 500 `ApiError` "Internal server error". It is logged by the logging policy (section 9, D-18). The process keeps serving requests.

## 7. API and Integration Design

Base path `/api/notes`. JSON is UTF-8. Every error response uses the `ApiError` shape:

```json
{ "status": 400, "error": "Bad Request", "message": "Validation failed",
  "fieldErrors": [ { "field": "title", "message": "title must not be blank" } ] }
```

`fieldErrors` is an empty array when it does not apply. Field names are exactly `title` and `description`. Clients and tests check the status, the field name and that a message is present, not the exact wording (Q-007).

| Method and path | Request | Success | Error responses | REQ |
|---|---|---|---|---|
| `POST /api/notes` | Header `Content-Type: application/json`. Header `Idempotency-Key` **required by the application**, pattern `[A-Za-z0-9_-]{1,64}` (bound as optional at the framework level, checked in the controller; see "Create check order"). Body `{"title": string, "description": string}` | **201** `Note` + `Location: /api/notes/{id}` (new). **200** `Note` (replay of the same key with the same content; nothing new stored) | See "Create check order" below. 409 key reused with different content. 500 unexpected | REQ-001..REQ-005, REQ-024..REQ-027, REQ-031 |
| `GET /api/notes` | none | **200** `[{"id": n, "title": s}, ...]` ordered by id descending (newest first). `[]` when empty | 500 unexpected | REQ-006, REQ-007, REQ-009 |
| `GET /api/notes/{id}` | `id`: long | **200** `{"id", "title", "description"}` | 400 non-numeric id. 404 not found | REQ-008, REQ-012 |
| `PUT /api/notes/{id}` | Body `{"title", "description"}` (same rules as create, no key) | **200** updated `Note` | 400 validation (before the existence check). 400 malformed. 404 not found (no change). 415. 500 | REQ-013, REQ-014, REQ-017, REQ-024..REQ-027 |
| `DELETE /api/notes/{id}` | none | **204** no body | 400 non-numeric id. 404 not found (no change) | REQ-020, REQ-023 |
| `GET /`, `/app.js`, `/style.css`, `/favicon.svg` | none | 200 static | 404 | REQ-001, REQ-029, REQ-034 |

### Create check order (DR-001)

Binding rules for `NoteController.create` (these make the order hold by construction, not by parameter order):

1. The body is declared `@Valid @RequestBody NoteRequest request`. The header is declared `@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey`. A missing header therefore resolves to `null` and never raises `MissingRequestHeaderException`. For readability, the body parameter is declared first.
2. No constraint annotation (`@Pattern`, `@NotBlank` and so on) is placed on any controller method parameter, and the controller class is not annotated with `@Validated`. Otherwise Spring MVC's built-in method validation would take over and report body errors as `HandlerMethodValidationException` instead of `MethodArgumentNotValidException`, and `fieldErrors` would be lost.
3. The first statement of the method body checks the key: `null`, empty, or not matching `[A-Za-z0-9_-]{1,64}` (this includes several `Idempotency-Key` headers that Spring joins with a comma) -> `throw new InvalidIdempotencyKeyException()`. Only then is the service called.

Resulting deterministic responses (first matching row wins):

| # | Condition | Status | `message` | `fieldErrors` | Stored | Service called |
|---|---|---|---|---|---|---|
| 1 | Foreign Host, or foreign Origin (filter, D-7) | 400 | Local-request rejection message | `[]` | No | No |
| 2 | `Content-Type` not JSON (any key state) | 415 | "Unsupported media type" | `[]` | No | No |
| 3 | Body missing or not valid JSON, or wrong JSON type (any key state) | 400 | "Request body is missing or not valid JSON" | `[]` | No | No |
| 4 | Body fails validation (any key state: present, missing or malformed) | 400 | "Validation failed" | One entry per failing field (`title`, `description`) | No | No |
| 5 | Body valid, key missing, empty or not matching the pattern | 400 | "Idempotency-Key header is required and must match [A-Za-z0-9_-]{1,64}" | `[]` | No | No |
| 6 | Body valid, key valid, key unused | 201 + `Location` | n/a | n/a | Yes, one note and one key row | Yes |
| 7 | Body valid, key valid, key used with the same content | 200 (stored note) | n/a | n/a | No new row | Yes |
| 8 | Body valid, key valid, key used with different content | 409 | Conflict message | `[]` | No | Yes |

Messages are illustrative except where tests need to distinguish row 4 from row 5: tests check `fieldErrors` is non-empty for row 4 and empty for row 5, and that the row 5 message mentions `Idempotency-Key` (Q-007).

On `PUT` the order is: (1) filter, (2) content type, (3) parse, (4) validation, (5) existence through the update row count. In both cases invalid input never touches the database (REQ-027) and never consumes a key.

### Validation rules (identical on create and update)

A code point is **blank** when any of these is true: `Character.isWhitespace(cp)`, `Character.isSpaceChar(cp)` (Unicode space separators, including NBSP and U+2003), `Character.getType(cp) == Character.FORMAT` (Unicode Cf, including U+200B zero-width space, U+200C/U+200D, U+2060 word joiner, U+FEFF, U+00AD soft hyphen and bidi controls), or `Character.isISOControl(cp)` (Unicode Cc, including U+0000). A value is non-blank when it contains at least one code point that is not blank (D-16).

Blank characters are still allowed **inside** a value that also has visible content (for example line breaks in a description, or a ZWJ inside an emoji sequence); such values are stored as typed (Q-011). Known limitation: some letter-category characters render invisibly (for example U+3164 Hangul filler); they count as content because they are not whitespace, format or control characters.

| Field | Rule | Message (illustrative, Q-007) | REQ |
|---|---|---|---|
| title | not null, at least one non-blank code point (rule above) | "title must not be blank" | REQ-024, REQ-025, REQ-026 |
| title | length <= 100 UTF-16 code units (consistent with HTML `maxlength` and H2 `VARCHAR(100)`) | "title must be at most 100 characters" | Q-004 |
| description | same blank rule | "description must not be blank" | REQ-024, REQ-025, REQ-026 |
| description | length <= 1000 UTF-16 code units | "description must be at most 1000 characters" | Q-004 |

Trimming (Q-011, existing behaviour kept): valid values are stored **as typed**, without trimming. Length is measured on the untrimmed value.

External integrations: none at runtime. No outbound network calls. Confluence and GitHub are SDLC-framework integrations, not application integrations.

## 8. Data Storage Design

Database: H2 2.5.252. App URL `jdbc:h2:file:./data/notes-v2`, unchanged, so the existing file `data/notes-v2.mv.db` is reused (RB-Q5, Q-006). Tests use `jdbc:h2:mem:${random.uuid};DB_CLOSE_DELAY=-1` through `src/test/resources/application.properties`, which shadows the main file on the test classpath. Tests that need a file database use a file in a JUnit `@TempDir`, never `./data` (section 12, D-19).

Schema: **unchanged DDL** (the statements are kept byte-for-byte; only the explanatory SQL comments are reworded, because the old comment mentions a 24-hour purge that no longer exists, D-5):

```sql
CREATE TABLE IF NOT EXISTS note (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(100)  NOT NULL,
    description VARCHAR(1000) NOT NULL,
    CONSTRAINT note_title_not_blank CHECK (LENGTH(TRIM(title)) > 0),
    CONSTRAINT note_description_not_blank CHECK (LENGTH(TRIM(description)) > 0)
);
CREATE TABLE IF NOT EXISTS create_request (
    request_key         VARCHAR(64) PRIMARY KEY,
    note_id             BIGINT      NOT NULL,
    request_fingerprint CHAR(64)    NOT NULL,
    created_at          TIMESTAMP   NOT NULL,
    FOREIGN KEY (note_id) REFERENCES note(id) ON DELETE CASCADE
);
```

- `note`: the only domain table. The `id` order provides "newest first" (Q-005). The check constraints are a database backstop for BR-001/BR-002, since `TRIM` handles only spaces. The application validator is the primary and stricter rule.
- `create_request`: one row per keyed create (REQ-005). `request_fingerprint` holds the 64-character lowercase hex SHA-256 of D-17 (fits `CHAR(64)`).
- `created_at` (DR-005): written by the repository as a bound parameter `LocalDateTime.now(ZoneOffset.UTC)`, that is **UTC wall-clock time without zone**, the same meaning as the rows written by the existing app (`Clock.systemUTC()`). The database default `CURRENT_TIMESTAMP` is **not** used, because it depends on the H2 session time zone and would mix time zones in the column. No `Clock` bean is needed (D-5). The value is informational only: never shown in the UI and never used for logic. This is not a note timestamp feature (Q-002). Rows are removed with their note (cascade). No purge job exists (D-5).
- Compatibility: because the DDL is identical and uses `IF NOT EXISTS`, starting the rebuilt app on the existing file creates nothing new and changes no rows. Old `create_request` rows, including any older than 24 hours from the previous purge-based app, are harmless: they reference existing notes and their keys are random UUIDs the new UI will not reuse. Their fingerprints use the old encoding (D-17, R-12). **No new database file is needed, and the old file is never deleted or reset** (section 9a of the requirements).
- Transactions: the keyed insert uses `TransactionTemplate` (note row and key row together). Update and delete are single statements and atomic by themselves.
- Backups and migration tooling: not applicable (no schema change; local single user). Section 12 recommends a manual user copy before the first manual start.

## 9. Security Architecture

| Concern | Measure | Trace |
|---|---|---|
| Network exposure | `server.address=127.0.0.1`. Not reachable from other hosts | CON-001 |
| Access control | None by design (no authentication or registration). The trust boundary is the local machine | CON-001, CON-002 |
| Cross-site and DNS-rebinding writes from other web pages (**security hardening, no REQ**) | `LocalRequestFilter`: Host must be `127.0.0.1` or `localhost` on the real local port. For non-GET/HEAD/OPTIONS requests, any `Origin` header must be exactly the local origin. Otherwise 400. JSON content type also forces a CORS preflight, and no CORS configuration is set, so cross-origin calls are not allowed. This protects against malicious web pages, which A-005 places outside REQ-033; it is therefore traced to CON-001 (local-only use) and the project security rules, not to REQ-033 | CON-001, `.claude/rules/security.md`, `.claude/rules/java-testing.md` (D-7) |
| Injection (SQL) | Only named-parameter SQL through `JdbcClient`. No string concatenation of input into SQL | REQ-031, REQ-033 |
| Injection (XSS) | The UI writes server data only with `textContent` and `createElement`. No `innerHTML` and no inline script or style. CSP `default-src 'self'; frame-ancestors 'none'`, plus `X-Content-Type-Options: nosniff` | REQ-031, REQ-029 |
| Input validation | Bean Validation on every write, including the invisible-character blank rule (D-16). Size limits bound request processing. The database constraints are a backstop | REQ-024..REQ-027, REQ-031 |
| Error disclosure | `ApiError` carries generic messages. Stack traces and SQL are never returned. Whitelabel page off | REQ-031 |
| Caching of personal data | `Cache-Control: no-store` on `/api/**` (set by the local request guard) | CON-001, security rules (hardening) |
| Secrets | None needed: the embedded H2 uses its default local user and no password is configured or committed. No tokens. `.env` and `.mcp.json` are gitignored | Security rules |
| Personal data in git | `/data/`, `*.mv.db` and `*.trace.db` are gitignored. Tests never open `./data` (`TestIsolationTest`) | Requirements section 9a, Q-006 |
| Personal data at runtime (pipeline) | No SDLC stage starts the app against `./data/notes-v2` without explicit user approval (section 12, D-19) | Requirements section 9a, security rules |
| Attack surface | H2 console disabled. Multipart disabled (no attachments) | CON-004 |
| Logging (DR-008) | Logging policy, D-18: (1) no log statement writes request bodies, note titles or descriptions; (2) for any exception that is a Spring `DataAccessException` or has a `java.sql.SQLException` in its cause chain, the 500 handler logs only the exception class name, the root-cause class name, and the SQL state and vendor error code if present, never `getMessage()` and never the stack trace, because H2 messages can contain the SQL and the offending values; (3) other unexpected exceptions are logged with their stack trace, which is acceptable because the application's own exception messages carry ids only, never note text, and JSON parse errors are handled by a dedicated handler that does not log; (4) handled client errors (400, 404, 405, 409, 415) are not logged; (5) `application.properties` sets no `logging.level` that enables framework DEBUG output, because Spring's resolver DEBUG lines echo exception messages | Security rules, REQ-031 |

## 10. Error Handling

| Failure type | Detection | Response and behaviour | UI behaviour | Trace |
|---|---|---|---|---|
| Missing or blank title/description (including invisible-only values), or over-length | Bean Validation `MethodArgumentNotValidException` during argument resolution | 400 with `fieldErrors` per field. No DB access. Wins over any key problem (section 7, row 4) | Per-field messages and alert. Values kept. Key kept. No success message | REQ-024..REQ-028 |
| Malformed or missing JSON body, wrong JSON type | `HttpMessageNotReadableException` | 400 "Request body is missing or not valid JSON". Not logged | Alert. Values kept | REQ-031 |
| Missing, empty or invalid `Idempotency-Key` (valid body) | Explicit check, first statement of `create` -> `InvalidIdempotencyKeyException` | 400, key message, `fieldErrors: []`. Service not called, nothing stored (section 7, row 5) | Alert (it does not happen with the shipped UI) | REQ-005 |
| Same key, different content | Fingerprint mismatch -> `IdempotencyConflictException` | 409 | Alert. **Typed values kept.** New key. List refresh. Next Save succeeds (6.2 step 13) | REQ-005, REQ-028 |
| Note not found (get, update, delete) | `Optional.empty()` or 0 rows -> `NoteNotFoundException` | 404 "Note {id} not found". No data change | Alert. Reset the form if editing that note. Hide details. List refresh | REQ-017, REQ-023 |
| Non-numeric id | `MethodArgumentTypeMismatchException` | 400 | n/a (the UI only sends numeric ids) | REQ-031 |
| Unknown route, wrong method, wrong media type | Spring MVC standard exceptions through `ResponseEntityExceptionHandler` | 404 / 405 / 415 `ApiError` | Alert | REQ-031 |
| Request from a foreign Host or Origin | `LocalRequestFilter` | 400 `ApiError`. The chain is not invoked | n/a | CON-001, security rules (D-7) |
| DB integrity violation (DR-014) | `DataIntegrityViolationException` (including `DuplicateKeyException` and foreign-key violations) reaching the web layer. It should never happen, because validation runs first and the repository handles the duplicate key internally | **500** "Internal server error" through the generic handler. No dedicated 400 mapping, so an escaped defect is visible as a server error and is not disguised as a validation failure. Logged sanitised (D-18) | Alert "Internal server error". Values kept | REQ-031, D-15 |
| Concurrent same-key insert | `DuplicateKeyException` inside the repository | Roll back, re-read, return the existing note (200). One retry if the winner vanished | Success | REQ-005 |
| Unexpected exception (DB file locked, I/O and so on) | `@ExceptionHandler(Exception.class)` | 500 "Internal server error". Logged by the logging policy (D-18) | Alert "Internal server error". Values kept. The page stays usable | REQ-031 |
| Network failure in the browser | `fetch` rejects | n/a | "Could not reach the server." Form values and create key kept | REQ-028, REQ-005, REQ-031 |
| Startup failure (port in use, DB file locked by another instance) | Spring Boot startup | The process exits with an error log. No data change | n/a | R-4 |

Principles: fail fast at the web boundary, report not-found through return values in persistence, use exceptions only from the service upward, use one error JSON shape, never swallow errors, never disguise a server defect as a client error, and never return internal detail.

## 11. Testing Architecture

Framework: the existing stack only. JUnit Jupiter, AssertJ, Mockito (`@MockitoBean`), MockMvc, `@WebMvcTest`, `@JdbcTest`, `@SpringBootTest`, Spring Boot's `OutputCaptureExtension` (part of the existing test starter) and Playwright 1.65.1. No new test dependency. Every test class names the REQ IDs it covers in its Javadoc, and every test method name or `@DisplayName` carries its REQ ID (or `CON-001` / `SEC` for hardening tests).

### 11.1 Determinism rules (DR-011, CLAUDE.md "Tests must be deterministic")

- No `Thread.sleep` and no fixed waits. Playwright uses web-first assertions with an explicit timeout. `Awaitility` is not used.
- Unique titles per test, an in-memory DB per Spring context, and `@TempDir` for file-DB tests. No test depends on execution order or on data from another test.
- Every wait on another thread is bounded: `CountDownLatch.await(10, SECONDS)` and `Future.get(10, SECONDS)`, asserting that the await returned `true`. A timeout fails the test with a clear message; it never hangs the build.
- Concurrency tests assert only outcomes that are independent of scheduling: final row counts, that every successful result references the same note id, and that exactly one result has `created=true`. They never assert which thread won.
- Timing tests (`PerformanceTest`): a warm-up phase of 20 iterations per operation whose timings are discarded, then a fixed 20 measured iterations per operation. The assertion is on the **maximum** measured duration per operation against the REQ-030 limit of 2000 ms (the requirement value, not a tuned value). Raw timings (min, median, max per operation) are written to the test output for the verifier. The seed data (1000 notes) is inserted through the repository, not timed.
- Time-dependent values are asserted by bracketing, not by exact value: the `created_at` test captures UTC now before and after the insert and asserts the stored value lies between them.
- Tests that capture logs assert only on the absence of a sentinel string and on the presence of a class name, not on full log lines.

### 11.2 Test classes

| Level | Test class (path under `src/test/java/org/example/notes`) | What is real / what is mocked | Covers |
|---|---|---|---|
| Unit | `web/NoteRequestValidationTest` | Plain `Validator`, no Spring | REQ-024, REQ-025, REQ-026, Q-004, Q-011: empty, null, spaces, tabs, line breaks only, NBSP, U+2003; **invisible-only values that must fail (D-16)**: U+200B only, U+FEFF only, U+0000 only, U+00AD only, a mix of U+200B, NBSP and tab; **values that must pass**: `"a​"`, a description with inner line breaks, an emoji ZWJ sequence; lengths 100/101 and 1000/1001 |
| Unit | `service/NoteServiceTest` + `service/FakeNoteRepository` | Hand-written in-memory fake repository, no DB | REQ-002, REQ-005 (replay, conflict, fingerprint), REQ-006, REQ-008, REQ-014, REQ-017, REQ-020, REQ-023. **Fingerprint (D-17)**: deterministic, 64 lowercase hex chars; `("a\u0000b","c")` and `("a","b\u0000c")` differ; `("ab","")` and `("a","b")` differ; two different lone surrogates differ; same key with the formerly colliding pair gives 409, not 200 |
| Web slice | `web/NoteControllerTest` (+ `web/LocalMockMvcConfig`) | MockMvc. `NoteService` mocked with `@MockitoBean` | Status codes, `Location`, list shape `{id,title}`, validation before not-found on PUT. **Create check order (DR-001), one test per row of the section 7 table**: (a) missing key + invalid body -> 400 with non-empty `fieldErrors` naming the field; (b) malformed key + invalid body -> 400 with `fieldErrors`; (c) missing key + valid body -> 400, key message, `fieldErrors` empty; (d) empty key and pattern-violating key + valid body -> same as (c); (e) missing key + malformed JSON -> 400 unreadable; (f) missing key + `text/plain` -> 415. In (a)..(f) `verifyNoInteractions(service)`. REQ-001..REQ-008, REQ-014, REQ-017, REQ-023..REQ-027 |
| Web slice | `web/GlobalExceptionHandlerTest` | MockMvc, mocked service that throws, `OutputCaptureExtension` | `ApiError` shape for 400/404/405/409/415/500. No internal detail. **DR-014**: service throws `DataIntegrityViolationException` -> 500 "Internal server error", no SQL in the body. **DR-008**: a `DataIntegrityViolationException` whose message contains a sentinel note text -> the captured log contains the class name and not the sentinel; a 400 validation failure with a sentinel title -> the sentinel is not in the log; malformed JSON containing a sentinel -> not in the log. REQ-026, REQ-031 |
| Web slice | `web/LocalRequestFilterTest` | MockMvc with explicit Host, Origin and port | Allowed and rejected Host/Origin, security headers. CON-001, security hardening (D-7) |
| Integration | `web/FilterRandomPortTest` | Full app on a random port, in-memory H2, JDK `HttpClient` | The filter uses the real local port. CON-001, security hardening (D-7) |
| Persistence | `persistence/JdbcNoteRepositoryTest` | `@JdbcTest`, in-memory H2 from the real `schema.sql` | Insert and read back, ordering by id descending, update/delete row counts, keyed insert replay, **concurrent same-key insert** (two threads behind a start latch, bounded waits, assertions per 11.1: one note row, one key row, both successful results share the note id, exactly one `created=true`), cascade removal of the key row, DB backstop constraints throw `DataIntegrityViolationException` at repository level, **`created_at` is UTC** (bracketing per 11.1). REQ-002, REQ-005, REQ-006, REQ-007, REQ-014, REQ-020, REQ-027 |
| Integration (API) | `NotesApiIntegrationTest` | Full stack, random port, in-memory H2, JDK `HttpClient` | End-to-end CRUD; REQ-005 double submit and retry give one note while deliberate identical content gives two; **missing key + valid body -> 400 and the note count is unchanged**; **409 recovery (DR-002)**: POST key K with values A -> 201; POST K with values B -> 409, count unchanged; POST new key with values B -> 201, both notes listed; invalid create leaves the count unchanged; invalid update leaves the note unchanged; 404 paths; recovery after invalid and malformed input. REQ-001..REQ-028, REQ-031, REQ-033 |
| Integration (storage) | `PersistenceRestartTest` | Two app starts on a file DB in `@TempDir`. One case pre-creates the DB with the existing DDL and rows, then starts the rebuilt app on it | Persistence across restart (REQ-002, Q-006). Compatibility with an existing `notes-v2` schema and its rows (RB-Q5). Never uses `./data` (D-19) |
| Context | `ContextLoadsTest` | Full context, in-memory H2 | Bound to 127.0.0.1, multipart and H2 console off. CON-001, CON-004 |
| Guard | `TestIsolationTest` | Full context | Datasource URL is `jdbc:h2:mem:`. `./data` is never opened (requirements section 9a, D-19) |
| Guard | `PackageStructureTest` | Import scan of `src/main/java` | Layer rules of section 2 (REQ-032 support; qualitative review still decides, Q-012) |
| Guard | `StaticUiGuardTest` | Reads the static files | No `innerHTML`, no inline `<script>` body or `style=`, `maxlength` 100/1000 present, no timestamp or search UI (REQ-007, Q-002, section 9) |
| Performance | `PerformanceTest` | Full stack over HTTP, file DB in `@TempDir`, 1000 notes seeded | Each of create, list, view, update and delete: max of 20 measured iterations after 20 warm-up iterations < 2000 ms (REQ-030, A-004, 11.1). Raw timings recorded in the output |
| Browser (tag `browser`) | `browser/NotesUiBrowserTest` + support (`BrowserTestSupport`, `BrowserSession`, `BrowserSpec`, `BrowserMatrix`, `BrowserReport`) | Real app on a random port with the in-memory test DB, real browsers, state reset through the API, no console errors allowed | UI scenarios: create with success message and list entry; empty state; title-only list newest first; view details; edit pre-fill and update; validation messages per field, values kept, then corrected resubmit succeeds; double-click Save gives one note; **409 recovery (DR-002)**: a Playwright route handler lets the first create POST reach the server (`route.fetch()`) and then aborts the response to the page, simulating a lost response; the test edits the values and saves again (same key, different content -> real 409), asserts the alert is shown, no success message, both fields still hold the edited values, the list shows the first note; then Save again -> success message and the edited note in the list. If `route.fetch()` followed by `route.abort()` is not supported by the Playwright version, the fallback is `route.fulfill` with a 409 `ApiError` on the second POST, recorded as a simulated conflict in the test name; delete confirm and cancel; 404 on edit and delete of a note removed through the API; list refreshed after each change. REQ-001..REQ-029, REQ-031, REQ-034 |
| Browser | `browser/BrowserLaunchTest` | Each browser of the matrix loads the page | REQ-034 |
| Unit | `browser/BrowserLaunchPolicyTest` | No browser | A required browser failing to launch is a failure. An optional one is a recorded skip. Chromium is never reported as Chrome or Edge (REQ-034 reporting rule, D-13) |

### 11.3 Browser matrix and evidence rules (Q-010, DR-012)

| Matrix entry | Launch | Required? | Counts as evidence for |
|---|---|---|---|
| Playwright Firefox build | bundled | Required (a launch failure fails the run) | Firefox (REQ-034) |
| Installed Chrome (`chrome` channel) | installed browser | Optional (absent -> skipped, reason recorded) | Chrome, **only when this entry ran** |
| Installed Edge (`msedge` channel) | installed browser | Optional (absent -> skipped, reason recorded) | Edge, **only when this entry ran** |
| Playwright Chromium build | bundled | Required (a launch failure fails the run) | **Additional evidence only** (Chromium engine). It is never reported as Chrome or Edge evidence |

`BrowserReport` writes one line per entry: browser name, ran or skipped, and the reason for a skip. The verifier reports Chrome and Edge as "skipped" whenever their channel did not run, even if Chromium passed. A skip is never reported as a pass.

### 11.4 Commands

For the verifier; nothing is run at this stage: `mvn test` runs everything. `mvn test -DexcludedGroups=browser` runs everything except the Playwright tests (standard Surefire JUnit Platform property, no pom change). Recommended order at verification: the non-browser suite first, then the browser suite (DR-009 item e, planner condition). The first Playwright run downloads browser binaries (R-5). All of these use in-memory or `@TempDir` databases only (D-19).

Not machine-verified: REQ-029 and REQ-032 are reviewed qualitatively at design and code review (Q-012). The guards above only support that review.

Existing tests: all are replaced (rewritten in place or deleted; section 16). Overwriting or deleting existing test files **requires Gate 2 approval** (requirements section 9a, RB-Q3).

## 12. Deployment Considerations

- Run locally from the project root: `mvn spring-boot:run`, or `java -jar target/NoteBook-1.0-SNAPSHOT.jar`, then open `http://127.0.0.1:8080/` or `http://localhost:8080/`. The relative path `./data/notes-v2` resolves against the working directory, so the app must be started from the project root to see the existing notes (R-3).
- A JDK supporting release 26 is required (unchanged).
- Only one instance can open the H2 file at a time. A second instance fails at startup without changing any data (R-4).
- No containers, cloud or CI changes (CON-005, CON-006).
- `./data/` stays gitignored. The rebuild never deletes or resets it.
- No configuration secrets. Only `application.properties`, whose property values are unchanged.

**Real-data safeguard (DR-010, D-19):**

- No SDLC pipeline stage (implementation, code review, verification, PR preparation) runs `mvn spring-boot:run`, `java -jar`, or any other command that starts the application with the main `application.properties` against `./data/notes-v2`, unless the user explicitly approves that specific action.
- Verification evidence comes only from tests, which use the in-memory database (`src/test/resources/application.properties`) or a file database in `@TempDir`. `TestIsolationTest` guards this.
- No stage opens, copies, reads, modifies or deletes `data/notes-v2.mv.db`.
- Recommendation for the user (done by the user, not by an agent): before the first manual start of the rebuilt app, copy `data/notes-v2.mv.db` to a backup location, for example `data/notes-v2.backup.mv.db`, while no instance is running.

## 13. Architecture Decisions

| Decision ID | Decision | Options considered | Reason | Trade-offs | Trace | Needs user choice? |
|---|---|---|---|---|---|---|
| D-1 | Layered Spring Boot monolith with static SPA, packages `model`, `validation`, `persistence`, `service`, `web` | (a) Same layered layout; (b) server-rendered templates (would need Thymeleaf, a new dependency); (c) split frontend project | Fits scope and existing stack. No new dependency | A JS client means UI logic is in JS, tested with Playwright | REQ-032, CON-007, RB-Q1, RB-Q4 | No |
| D-2 | Rewrite in place: keep paths and package; dispositions per section 16 | (a) In place; (b) new classes plus deletion of old ones | Accepted RB-Q1 default. Minimal churn, clear diff | Rewritten files keep old names even where a different name might be nicer | RB-Q1, RB-Q2, RB-Q3 | Gate 2 approval of section 16 |
| D-3 | Keep the DDL unchanged and reuse `./data/notes-v2` | (a) Unchanged schema, same file; (b) new schema in a new file `notes-v3` | No requirement needs a schema change. Existing notes survive without migration | `create_request.created_at` stays although it is not needed for logic | RB-Q5, REQ-002 | No |
| D-4 | Duplicate-safe create through a **mandatory** client-generated `Idempotency-Key` per submission, stored atomically with the note and fingerprint-checked. Same key and content -> 200 replay; same key with different content -> 409. The key is mandatory at the application level but bound as optional at the framework level and checked explicitly after body validation (section 7, "Create check order") | (a) Mandatory key; (b) optional key as today (an unkeyed create path stays); (c) content-based de-dup within a time window (rejected: Q-003 allows identical content); (d) client-side button disabling only (rejected: not server-side) | Q-003 requires server-side protection of repeated submissions while allowing deliberate identical content. A mandatory key makes this hold for every create and removes a second code path. Framework-optional binding keeps body validation errors first (REQ-027) | API clients other than the UI must send a key. Behaviour change versus the existing app (API only; the UI always sent a key) | REQ-005, REQ-027, Q-003 | **Yes (confirm a)**. Design reviewer agrees it is in scope (DR-004) |
| D-5 | No key-expiry purge. Key rows are removed only by cascade when their note is deleted. `created_at` is bound by the repository as `LocalDateTime.now(ZoneOffset.UTC)` (UTC, same meaning as existing rows). `ClockConfig` is deleted | (a) No purge, UTC bound in the repository; (b) keep the 24-hour purge with an injected `Clock`; (c) `CURRENT_TIMESTAMP` (rejected in iteration 2: session time zone, mixed column, DR-005); (d) `LOCALTIMESTAMP` (rejected: local time, mixed with old UTC rows) | The key table is bounded by the note table through the cascade. Less code. UTC keeps the column consistent with existing rows | A retry with a very old key still replays. This is harmless, because keys are random per submission. `created_at` is checked by bracketing, not exact value | REQ-005, REQ-032 | **Yes (approve deletion of `ClockConfig.java`)** |
| D-6 | The list returns `NoteSummary{id,title}`. Details and edit pre-fill use `GET /{id}` | (a) Summary DTO; (b) full notes in the list, hidden in the UI | Title-only list per Q-002. Edit always shows the stored values and detects deleted notes | One extra request per Edit click (local, negligible against REQ-030) | REQ-007, REQ-008, REQ-012, REQ-017 | Yes (new file `model/NoteSummary.java`, Gate 2) |
| D-7 | Keep the `LocalRequestFilter` (Host/Origin guard plus CSP, nosniff and no-store headers) as a **retained security control (security hardening, no REQ)** | (a) Keep; (b) drop and rely on loopback binding only | A loopback-bound app is still reachable from web pages in the user's browser (DNS rebinding, cross-site requests). The control already exists, adds no dependency, and enforces CON-001 (local-only use) and the project rules (`.claude/rules/security.md`; `.claude/rules/java-testing.md` "Validate external input"). It is **not** traced to REQ-033, because A-005 limits REQ-033 to accidental or invalid operations by the local user, not malicious actors (DR-003) | One component traced to a constraint and project rules instead of a REQ | CON-001, project security rules | **Yes (Gate 2 approval of keeping it)**. The design reviewer confirmed it is in scope as a retained security control (DR-003, review section 7) |
| D-8 | Drop the custom strict JSON coercion (`JsonConfig`). Use Spring Boot's default Jackson 3 mapper | (a) Drop; (b) keep strict coercion (numbers and booleans rejected as text) | Not required by any source page. Malformed JSON and arrays or objects are still rejected (400) | `{"title": 123}` would be accepted as the text "123" (still validated for blank and length). Visible behaviour change (DR-013) | REQ-031, REQ-032 | **Yes (approve deletion of `JsonConfig.java` and `StrictJsonTest.java`)** |
| D-9 | Standard 415 for unsupported content type (the existing app mapped it to 400) | (a) 415; (b) keep the 400 mapping | Correct HTTP semantics, less custom code | API behaviour change for non-JSON clients only | REQ-031 | No |
| D-10 | Validation at the web boundary (Bean Validation), checked before any key or DB access. Database CHECK constraints as backstop. Values stored untrimmed | (a) As described; (b) validation in the service as well; (c) trim before saving | One source of truth, invalid input never reaches the DB. Q-011 keeps the existing behaviour (no trim) | Leading and trailing spaces are stored as typed | REQ-024..REQ-027, BR-001, BR-002, BR-004, Q-011 | No |
| D-11 | No client-side validation logic beyond HTML `maxlength` and `novalidate`. The server's `fieldErrors` drive the field messages | (a) Server-driven; (b) duplicate the rules in JS | DRY: the rules live in one place | One round trip to see a message (local, fast) | REQ-026, REQ-029, REQ-032 | No |
| D-12 | `pom.xml` unchanged, including the unused gson dependency | (a) Unchanged; (b) remove gson (pom change) | RB-Q4: the stack is unchanged. No code uses gson | An unused dependency stays on the classpath | RB-Q4, CON-007 | Optional: the user may later approve gson removal separately. Not proposed now |
| D-13 | Browser matrix (section 11.3): Playwright Firefox and Chromium builds required; installed Chrome and Edge channels optional with recorded skip. **Chromium is additional evidence only and never counts as Chrome or Edge evidence**; Chrome and Edge count as covered only when their own channel ran, otherwise they are reported as skipped | (a) As described; (b) require installed Chrome and Edge (fails on machines without them) | Bundled builds are always available. The installed browsers depend on the machine. Honest reporting per Q-010 (DR-012) | Chrome or Edge evidence may be missing on a machine without them; this is reported, not hidden | REQ-034, Q-010 | No |
| D-14 | Plain JDBC (`JdbcClient`) without an ORM | (a) JdbcClient; (b) Spring Data JDBC or JPA (new dependency) | Existing dependency. Two simple tables | Hand-written SQL | REQ-032, CON-007 | No |
| D-15 | No dedicated mapping of `DataIntegrityViolationException` to 400. Integrity violations that reach the web layer are 500 through the generic handler (iteration 2, DR-014) | (a) 500 (no mapping); (b) 400 for CHECK/NOT NULL only, by inspecting the H2 error code; (c) 400 for all integrity violations (iteration 1, rejected: hides defects such as an escaped duplicate key) | Validation runs first, so a violation means a defect. A 500 makes it visible. No vendor-specific error-code parsing. Same as the existing app, which has no such mapping | A defect shows the generic "Internal server error" in the UI rather than a field message | REQ-031, REQ-027 | No |
| D-16 | Blank rule: whitespace, Unicode space separators, format characters (Cf) and ISO control characters (Cc) are all blank; a value needs at least one other code point (iteration 2, DR-007) | (a) Treat Cf and Cc as blank; (b) document them as content (current behaviour) | A value of only U+200B, U+FEFF or U+0000 looks empty, which is what REQ-025 forbids. Small change in one validator | Narrows accepted input compared with the existing app. Existing stored rows that consist only of such characters still list and view; editing them requires valid input (R-2). Some invisible letter-category characters (U+3164) still count as content | REQ-025, BR-002 | Visible at Gate 2 as a small behaviour change; no separate choice needed unless the user prefers (b) |
| D-17 | Request fingerprint = lowercase hex SHA-256 over: version byte `0x01`, then per field (title, description) a 4-byte big-endian length in UTF-16 code units followed by each code unit as 2 bytes big-endian (iteration 2, DR-006) | (a) Length-prefixed code units; (b) canonical JSON array of the two strings; (c) title + U+0000 + description (iteration 1 and existing code, rejected: ambiguous when a value contains U+0000) | Injective by construction, no charset replacement of lone surrogates, no JSON library dependency in the service, fits `CHAR(64)` | Fingerprints stored by the old app use the old encoding, so a replay of an old-app key would give 409 instead of 200 (R-12) | REQ-005, Q-003 | No |
| D-18 | Logging policy (section 9 "Logging"): no bodies or note text; database exceptions logged by class names, SQL state and error code only; other unexpected exceptions with stack trace; handled client errors not logged; no framework DEBUG logging configured (iteration 2, DR-008) | (a) Sanitise database exceptions only; (b) sanitise every 500 (no stack traces at all); (c) log everything (iteration 1 default) | H2 messages are the realistic source of note text in logs. Keeping stack traces for non-database defects keeps local debugging practical | A database defect must be reproduced to see its SQL detail | Security rules, REQ-031 | No |
| D-19 | Real-data safeguard (section 12): no pipeline stage starts the app against `./data/notes-v2` without explicit user approval; all verification uses in-memory or `@TempDir` databases; the user is advised to back up the file before the first manual start (iteration 2, DR-010) | (a) Explicit stage rule; (b) rely on the identical DDL only | Requirements section 9a calls the file user data. Low cost, removes an avoidable risk | The rebuilt app is not smoke-tested against real data by the pipeline; the user does that manually | Requirements section 9a, security rules | No |

## 14. Risks

| ID | Risk | Likelihood / impact | Mitigation |
|---|---|---|---|
| R-1 | A rebuild overwrites working code and tests. A regression could go unnoticed before the new tests exist | Medium / High | Gate 2 approves section 16 file by file. New REQ-traced tests are written in the same tasks as the code. The full suite runs at verification. Git history keeps the old versions (no destructive git operations). Planner conditions DR-009 (base commit, clean `src/`, only the three approved deletions, per-task tests, non-browser suite before browser suite) |
| R-2 | Existing rows in `./data/notes-v2` that fail the new validator (for example NBSP-only or U+200B-only text, which passes the DB `TRIM` check) | Low / Low | Such notes still list and view correctly. Editing requires valid input (BR-004). The DDL is not changed, so no row is rejected at startup |
| R-3 | Starting the app from another working directory creates an empty `./data/notes-v2` elsewhere, which can look like data loss | Medium / Medium | Documented in deployment (section 12). The URL is unchanged, so behaviour matches today |
| R-4 | H2 file lock: a second instance, or an IDE DB tool holding the file, prevents startup | Low / Low | Fail-fast startup. No data change. Documented |
| R-5 | Playwright needs to download browsers (network) and the Edge or Chrome channel may be absent, so browser evidence is partial | Medium / Medium | Evidence rules of section 11.3 (D-13). Skips are recorded and never reported as passes. Chromium is never reported as Chrome or Edge. `-DexcludedGroups=browser` gives non-browser evidence separately |
| R-6 | Concurrent same-key inserts in H2 may wait for a row lock or hit a lock timeout instead of a clean duplicate-key error | Low / Medium | Short transaction. The repository treats a duplicate key by re-reading. Concurrent-insert tests use bounded waits (11.1). If a lock timeout is observed, it surfaces as 500 and the developer reports it rather than hiding it |
| R-7 | Making `Idempotency-Key` mandatory (D-4) breaks external scripts that POST without it | Low / Low | Single-user local app. Only the shipped UI is a client. A clear 400 message |
| R-8 | Performance on slow machines: a measured iteration may exceed 2 s on a heavily loaded machine | Low / Medium | Warm-up and fixed iteration counts (11.1). Raw timings recorded. A failure is reported with the numbers, not retried silently |
| R-9 | `window.confirm` behaviour differs across browsers or test automation | Low / Low | Playwright dialog handlers accept or dismiss explicitly in each browser test |
| R-10 | `LocalRequestFilter` (D-7, security hardening) could reject legitimate access through a different host name (for example the machine name) | Low / Low | The `notes.allowed-hosts` property is configurable. The default is `127.0.0.1,localhost` |
| R-11 | Upstream wording inconsistency in `01-requirements.md` (sections 11 and 13 say "still open") | Low / Low | Interpreted per the approval line (all defaults accepted). The orchestrator may tidy the wording (DR-015) |
| R-12 | The fingerprint encoding changes (D-17), so a create retried with a key issued by the old app (a browser tab open across the upgrade, whose first attempt reached the server) gets 409 instead of a 200 replay | Very low / Low | The UI handles 409 by keeping the values and issuing a new key (6.2 step 13). The list refresh shows the earlier note, so the user can see it before saving again |
| R-13 | The 409 browser scenario relies on Playwright `route.fetch()` followed by `route.abort()` | Low / Low | Fallback `route.fulfill` with a 409, labelled as simulated (section 11.2). `NotesApiIntegrationTest` covers the real 409 server path in any case |

## 15. Requirement Traceability

| Requirement ID | Architecture Component(s) | Section / Decision | Planned test evidence |
|---|---|---|---|
| REQ-001 | UI shell (form), UI controller, NoteController `POST`, NoteRequest | 5, 6.2, 7 | NoteControllerTest, NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-002 | NoteService.create, JdbcNoteRepository.insertIdempotent, schema `note`, file H2 config | 6.2, 8, D-3 | JdbcNoteRepositoryTest, NotesApiIntegrationTest, PersistenceRestartTest |
| REQ-003 | UI controller (status region on 2xx only) | 6.2 | NotesUiBrowserTest |
| REQ-004 | UI controller (refresh after create), `GET /api/notes` | 6.1, 6.2 | NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-005 | Idempotency-Key in the UI controller, NoteController key check (framework-optional binding, explicit check), NoteService fingerprint (D-17), JdbcNoteRepository atomic keyed insert, `create_request` | 6.2, 7, 8, D-4, D-5, D-17 | NoteServiceTest (fingerprint), NoteControllerTest (check order), JdbcNoteRepositoryTest (concurrent), NotesApiIntegrationTest, NotesUiBrowserTest (double-click, 409 recovery) |
| REQ-006 | NoteController `GET`, NoteService.list, JdbcNoteRepository.findAllSummaries | 6.1, 7 | JdbcNoteRepositoryTest, NotesApiIntegrationTest |
| REQ-007 | NoteSummary, `ORDER BY id DESC`, UI list rendering (title only) | 6.1, 7, D-6 | NoteControllerTest, JdbcNoteRepositoryTest, StaticUiGuardTest, NotesUiBrowserTest |
| REQ-008 | `GET /api/notes/{id}`, details panel | 6.3, D-6 | NoteControllerTest, NotesUiBrowserTest |
| REQ-009 | UI empty-state message (shown only after a successful empty list) | 6.1 | NotesUiBrowserTest |
| REQ-010 | UI refresh after update or delete, details re-render or hide | 6.4, 6.5 | NotesUiBrowserTest, NotesApiIntegrationTest |
| REQ-011 | Edit button per list item | 5, 6.4 | NotesUiBrowserTest |
| REQ-012 | Edit pre-fill via `GET /{id}` | 6.4, D-6 | NotesUiBrowserTest |
| REQ-013 | Edit form (both fields editable), `PUT` | 6.4, 7 | NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-014 | NoteService.update, JdbcNoteRepository.update | 6.4, 8 | JdbcNoteRepositoryTest, NotesApiIntegrationTest |
| REQ-015 | UI status region "Note updated." | 6.4 | NotesUiBrowserTest |
| REQ-016 | UI refresh after update | 6.4 | NotesUiBrowserTest |
| REQ-017 | NoteNotFoundException -> 404, UI not-found handling on edit and save | 6.4, 10 | NoteServiceTest, NoteControllerTest, NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-018 | Delete button per list item | 5, 6.5 | NotesUiBrowserTest |
| REQ-019 | `window.confirm` before `DELETE` | 6.5 | NotesUiBrowserTest |
| REQ-020 | `DELETE` endpoint, JdbcNoteRepository.delete, cascade of the key row | 6.5, 8 | JdbcNoteRepositoryTest, NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-021 | UI: on cancel no request is sent | 6.5 | NotesUiBrowserTest |
| REQ-022 | UI status region "Note deleted." | 6.5 | NotesUiBrowserTest |
| REQ-023 | 0 rows -> 404, UI handling plus refresh | 6.5, 10 | NoteServiceTest, NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-024 | NonBlankText, NoteRequest, DB backstop | 7, 8, D-10 | NoteRequestValidationTest, NoteControllerTest, NotesApiIntegrationTest |
| REQ-025 | NonBlankTextValidator (whitespace, space separators, format and control characters) | 7, D-10, D-16 | NoteRequestValidationTest, NotesApiIntegrationTest |
| REQ-026 | `ApiError.fieldErrors`, UI per-field messages | 7, 10, D-11 | GlobalExceptionHandlerTest, NoteControllerTest, NotesUiBrowserTest |
| REQ-027 | Validation during argument resolution, before the key check and any DB access; single-statement update | 6.2, 6.4, 7 (Create check order), D-4, D-10 | NoteControllerTest (check-order rows), NotesApiIntegrationTest, JdbcNoteRepositoryTest |
| REQ-028 | UI keeps values on 400, 409, 5xx and network failure; resubmission allowed and succeeds | 6.2 steps 12-15, 6.4 step 7, 10 | NotesUiBrowserTest (400 resubmit, 409 recovery), NotesApiIntegrationTest (409 then new key -> 201) |
| REQ-029 | UI shell and controller (simple single page, clear messages, accessible roles) | 5, 9, D-11 | Qualitative review (Q-012). NotesUiBrowserTest, StaticUiGuardTest as support |
| REQ-030 | Indexed PK lookups, title-only list, local single process | 6, 8 | PerformanceTest (max per operation < 2000 ms, 1000 notes, warm-up, fixed iterations) |
| REQ-031 | GlobalExceptionHandler, ApiError, validation, UI error handling, logging policy | 6.6, 9, 10, D-15, D-18 | GlobalExceptionHandlerTest, NotesApiIntegrationTest (valid request succeeds after invalid ones) |
| REQ-032 | Layering rules, small single-purpose classes, no unused code paths | 2, 5, D-1, D-5, D-8, D-14 | PackageStructureTest (support). Qualitative code review (Q-012) |
| REQ-033 | Confirm-before-delete, validation-before-write, atomic writes, cancel-without-save (accidental or invalid operations by the local user, A-005) | 6.4, 6.5, 9 (SQL injection), D-10 | NotesApiIntegrationTest, NotesUiBrowserTest |
| REQ-034 | Plain standards-based HTML, CSS and JS (no framework), browser matrix with honest evidence rules | 3, 11.3, D-13 | NotesUiBrowserTest, BrowserLaunchTest, BrowserLaunchPolicyTest (skips recorded; Chromium never counted as Chrome or Edge) |
| BR-001, BR-002 | NonBlankText, NoteRequest, DB checks | 7, 8, D-16 | NoteRequestValidationTest |
| BR-003 | `window.confirm` | 6.5 | NotesUiBrowserTest |
| BR-004 | Validation before update | 6.4 | NotesApiIntegrationTest |
| CON-001..CON-007 | Loopback binding, no auth, no sharing, multipart off, no cloud, local run, unchanged stack | 3, 9, 12 | ContextLoadsTest, TestIsolationTest, review |
| Security hardening (no REQ): CON-001 + project security rules | LocalRequestFilter (Host/Origin guard, CSP, nosniff, no-store) | 5, 9, 10, D-7 | LocalRequestFilterTest, FilterRandomPortTest |
| Security rules (no REQ): logging and real-data safeguard | GlobalExceptionHandler logging policy; pipeline rule for `./data/notes-v2` | 9, 12, D-18, D-19 | GlobalExceptionHandlerTest (log capture), TestIsolationTest |

All 34 REQ IDs (REQ-001..REQ-034) appear above. `LocalRequestFilter` is no longer listed under REQ-031 or REQ-033 (DR-003).

## 16. File Disposition (RB-Q1, RB-Q2, RB-Q3, requirements section 9a)

Every existing file under `src/main` and `src/test` (51 files, inspected read-only), plus the new files. "Rewrite in place" = same path, new content written for this rebuild (the content may end up close to the existing file; the design reviewer and planner accept matching content when it is written against the REQ IDs, DR-017). **Every row other than "keep unchanged" overwrites, deletes or adds a file under `src/`, and needs explicit Gate 2 approval through `05-plan.md`** (requirements section 9a).

Iteration 2: **no disposition changed** (same 3 deletes, 1 new, 1 keep, 47 overwrites). Only the "Reason" and "Trace" texts of rows 6, 8, 10, 14, 17, 20, 24, 36, 38, 39, 40, 41, 42 and 45 were updated to reflect the iteration-2 decisions.

Paths: `M/` = `src/main/java/org/example/notes/`, `R/` = `src/main/resources/`, `T/` = `src/test/java/org/example/notes/`, `TR/` = `src/test/resources/`.

### 16.1 Main code and resources (25 existing + 1 new)

| # | File | Disposition | Reason | Trace |
|---|---|---|---|---|
| 1 | `M/NotesApplication.java` | Rewrite in place | Bootstrap. Likely identical content | REQ-032 |
| 2 | `M/ClockConfig.java` | **Delete** | No time-dependent logic after D-5 (no key purge; UTC bound inline in the repository) | REQ-005, REQ-032 (D-5) |
| 3 | `M/model/Note.java` | Rewrite in place | Domain record | REQ-002, REQ-008, A-003 |
| 4 | `M/model/NoteSummary.java` | **New** | Title-only list payload | REQ-007 (D-6) |
| 5 | `M/validation/NonBlankText.java` | Rewrite in place | Blank rule constraint | REQ-024, REQ-025 |
| 6 | `M/validation/NonBlankTextValidator.java` | Rewrite in place | Validator implementation, including format and control characters as blank | REQ-024, REQ-025 (D-16) |
| 7 | `M/persistence/NoteRepository.java` | Rewrite in place | Port without the unkeyed `insert`; adds `findAllSummaries` | REQ-002, REQ-005, REQ-006, REQ-007, REQ-014, REQ-020 |
| 8 | `M/persistence/JdbcNoteRepository.java` | Rewrite in place | JDBC implementation without purge or `Clock` bean; `created_at` bound as UTC | REQ-002, REQ-005..REQ-007, REQ-014, REQ-020 (D-5) |
| 9 | `M/persistence/IdempotentInsert.java` | Rewrite in place | Keyed insert result | REQ-005 |
| 10 | `M/service/NoteService.java` | Rewrite in place | Use cases. The unkeyed `create` is removed. Unambiguous fingerprint | REQ-002, REQ-005, REQ-006, REQ-008, REQ-014, REQ-017, REQ-020, REQ-023 (D-17) |
| 11 | `M/service/CreateResult.java` | Rewrite in place | Create outcome (new or replay) | REQ-005 |
| 12 | `M/service/NoteNotFoundException.java` | Rewrite in place | Not-found signal | REQ-017, REQ-023 |
| 13 | `M/service/IdempotencyConflictException.java` | Rewrite in place | Key reused with different content | REQ-005 |
| 14 | `M/web/NoteController.java` | Rewrite in place | REST mapping, mandatory key bound framework-optional and checked after body validation, summary list | REQ-001..REQ-028 (API) (D-4) |
| 15 | `M/web/NoteRequest.java` | Rewrite in place | Request DTO with constraints | REQ-024..REQ-027, Q-004 |
| 16 | `M/web/ApiError.java` | Rewrite in place | Error shape | REQ-026, REQ-031 |
| 17 | `M/web/GlobalExceptionHandler.java` | Rewrite in place | Error mapping. The 415-to-400 override is removed (D-9). No integrity-to-400 mapping (D-15). Logging policy (D-18) | REQ-017, REQ-023, REQ-026, REQ-031 |
| 18 | `M/web/InvalidIdempotencyKeyException.java` | Rewrite in place | Now also covers a missing or empty key | REQ-005 |
| 19 | `M/web/JsonConfig.java` | **Delete** | Strict coercion dropped (D-8) | REQ-031, REQ-032 (D-8) |
| 20 | `M/web/LocalRequestFilter.java` | Rewrite in place | Local Host/Origin guard and headers; retained security control | CON-001, project security rules (D-7) |
| 21 | `R/application.properties` | Rewrite in place, **property values unchanged** (in particular `spring.datasource.url=jdbc:h2:file:./data/notes-v2`); no framework DEBUG logging level added | Comments refreshed; configuration preserved | REQ-002, CON-001, CON-004, Q-006, RB-Q5 |
| 22 | `R/schema.sql` | Rewrite in place, **DDL statements unchanged** (comments only) | Data compatibility; the comment no longer mentions the purge | REQ-002, REQ-005, RB-Q5 (D-3, D-5) |
| 23 | `R/static/index.html` | Rewrite in place | Rebuilt UI shell with per-field message slots | REQ-001, REQ-007..REQ-009, REQ-011, REQ-018, REQ-026, REQ-029, REQ-034 |
| 24 | `R/static/app.js` | Rewrite in place | Rebuilt UI controller (summary list, fetch-on-edit, field messages, mandatory key, values kept on 400/409/5xx/network failure, new key on 409) | REQ-001..REQ-028, REQ-031, REQ-033, REQ-034 |
| 25 | `R/static/style.css` | Rewrite in place | Styles for the rebuilt shell (field errors) | REQ-029, REQ-034 |
| 26 | `R/static/favicon.svg` | **Keep unchanged** | Static asset with no behaviour | REQ-029 |

### 16.2 Tests and test resources (26 existing, 0 new)

| # | File | Disposition | Reason | Trace |
|---|---|---|---|---|
| 27 | `TR/application.properties` | Rewrite in place (in-memory URL kept) | Test isolation | Q-006, requirements section 9a, D-19 |
| 28 | `T/ContextLoadsTest.java` | Rewrite in place | Context and local config | CON-001, CON-004 |
| 29 | `T/TestIsolationTest.java` | Rewrite in place | Never touch `./data` | Q-006, requirements section 9a, D-19 |
| 30 | `T/PackageStructureTest.java` | Rewrite in place | Layer rules of section 2 | REQ-032 |
| 31 | `T/StaticUiGuardTest.java` | Rewrite in place | Static UI guards | REQ-007, REQ-029, section 9 |
| 32 | `T/NotesApiIntegrationTest.java` | Rewrite in place | End-to-end API, including missing-key and 409 recovery | REQ-001..REQ-028, REQ-031, REQ-033 |
| 33 | `T/PersistenceRestartTest.java` | Rewrite in place | Restart persistence and existing-schema compatibility | REQ-002, Q-006, RB-Q5 |
| 34 | `T/PerformanceTest.java` | Rewrite in place | Under 2 s per operation, deterministic method (11.1) | REQ-030 |
| 35 | `T/persistence/JdbcNoteRepositoryTest.java` | Rewrite in place | Storage, ordering, concurrent keyed insert, cascade, UTC `created_at` | REQ-002, REQ-005..REQ-007, REQ-014, REQ-020, REQ-027 |
| 36 | `T/service/NoteServiceTest.java` | Rewrite in place | Service rules, fingerprint encoding | REQ-002, REQ-005, REQ-014, REQ-017, REQ-020, REQ-023 (D-17) |
| 37 | `T/service/FakeNoteRepository.java` | Rewrite in place | Test fake for the new port | (support for #36) |
| 38 | `T/web/NoteControllerTest.java` | Rewrite in place | Web slice, create check-order rows | REQ-001..REQ-008, REQ-014, REQ-017, REQ-023..REQ-027 (D-4) |
| 39 | `T/web/GlobalExceptionHandlerTest.java` | Rewrite in place | Error shape, integrity -> 500, log sanitising | REQ-026, REQ-031 (D-15, D-18) |
| 40 | `T/web/NoteRequestValidationTest.java` | Rewrite in place | Validation rules, invisible-character cases | REQ-024..REQ-026, Q-004 (D-16) |
| 41 | `T/web/LocalRequestFilterTest.java` | Rewrite in place | Filter rules | CON-001, project security rules (D-7) |
| 42 | `T/web/FilterRandomPortTest.java` | Rewrite in place | Real-port check | CON-001, project security rules (D-7) |
| 43 | `T/web/LocalMockMvcConfig.java` | Rewrite in place | MockMvc Host support | (support for #38, #39) |
| 44 | `T/web/StrictJsonTest.java` | **Delete** | Its subject (`JsonConfig`) is deleted (D-8). Malformed-JSON cases move to #39 and #32 | REQ-031 (D-8) |
| 45 | `T/browser/NotesUiBrowserTest.java` | Rewrite in place | UI scenarios, including 409 recovery | REQ-001..REQ-029, REQ-031, REQ-034 |
| 46 | `T/browser/BrowserLaunchTest.java` | Rewrite in place | Each browser loads the page | REQ-034 |
| 47 | `T/browser/BrowserLaunchPolicyTest.java` | Rewrite in place | Required versus optional policy, Chromium not counted as Chrome or Edge | REQ-034 (D-13) |
| 48 | `T/browser/BrowserTestSupport.java` | Rewrite in place | Playwright base | (support, REQ-034) |
| 49 | `T/browser/BrowserSession.java` | Rewrite in place | Per-test context and console error capture | (support, REQ-031, REQ-034) |
| 50 | `T/browser/BrowserSpec.java` | Rewrite in place | Matrix entry | (support, REQ-034) |
| 51 | `T/browser/BrowserMatrix.java` | Rewrite in place | Matrix and launch policy | (support, REQ-034) |
| 52 | `T/browser/BrowserReport.java` | Rewrite in place | Ran or skipped report lines | (support, REQ-034) |

### 16.3 Summary

| Disposition | Count | Files |
|---|---|---|
| Delete | 3 | `M/ClockConfig.java`, `M/web/JsonConfig.java`, `T/web/StrictJsonTest.java` |
| New | 1 | `M/model/NoteSummary.java` |
| Keep unchanged | 1 | `R/static/favicon.svg` |
| Rewrite in place (overwrite) | 47 | All other rows above (22 main and resource files, 25 test and test-resource files) |
| **Total existing** | **51** | 3 delete + 1 keep + 47 overwrite |

Outside `src/`: no file is changed by the rebuild design (`pom.xml`, `.gitignore`, `./data/notes-v2.mv.db`, root documents and earlier runs untouched). No file moves or renames.

## 17. Revision History / Design Review Resolution

### 17.1 Revision history

| Iteration | Date | Status | Summary |
|---|---|---|---|
| 1 | 2026-12-18 | submitted | Initial architecture. Design review iteration 1: `changes_requested` (0 Critical, 0 High, 4 Medium, 8 Low, 5 Informational) |
| 2 | 2026-12-18 | submitted | Resolves the blocking findings DR-001, DR-002 and DR-003. Addresses all recommended findings DR-005..DR-008, DR-010..DR-012 and DR-014. New decisions D-15..D-19. New risks R-12, R-13. No change to `pom.xml`, Java release, dependencies, DDL, File Disposition counts or requirements |

### 17.2 Design review resolution (iteration 1 findings)

| Finding | Severity | Resolution | Sections changed |
|---|---|---|---|
| DR-001 | Medium (blocking) | **Resolved.** The header is bound with `@RequestHeader(required = false)`, the body with `@Valid @RequestBody`, no constraint annotations on controller parameters and no `@Validated` on the class (prevents method validation from replacing `MethodArgumentNotValidException`). The key is checked explicitly as the first statement of the method. A deterministic 8-row response table defines status, message, `fieldErrors`, storage and service call for every combination. `NoteControllerTest` gets one case per row (a)..(f), `NotesApiIntegrationTest` checks missing key + valid body stores nothing | 5, 6.2 steps 4-5, 7 ("Create check order"), 10, 11.2, 13 D-4, 15 REQ-005/REQ-027, 16 rows 14, 38 |
| DR-002 | Medium (blocking) | **Resolved.** On 409 the UI keeps the typed title and description, shows the alert and no success message, issues a new key and refreshes the list; the next Save succeeds. Values are also kept on 5xx. Tests: `NotesApiIntegrationTest` (K+A -> 201, K+B -> 409, new key + B -> 201) and a `NotesUiBrowserTest` scenario with a lost response via `route.fetch()`/`route.abort()` (fallback simulated 409, R-13) | 5 (UI controller), 6.2 steps 1, 13-15, 6.4 step 7, 10, 11.2, 14 R-13, 15 REQ-028, 16 rows 24, 32, 45 |
| DR-003 | Medium (blocking) | **Resolved.** `LocalRequestFilter` is re-traced to CON-001 and the project security rules and labelled "security hardening, no REQ". REQ-033 and REQ-031 no longer cite it; A-005 is quoted as the reason. The no-store header moved with it. D-7 records the reviewer's scope confirmation, subject to Gate 2 approval | 4, 5, 9, 10, 11.2, 13 D-7, 14 R-10, 15 (REQ-031, REQ-033, new hardening row), 16 rows 20, 41, 42 |
| DR-004 | Informational | No change needed. D-4 option (a) remains a Gate 2 user confirmation | 13 D-4 (note added) |
| DR-005 | Low | **Fixed.** `created_at` is bound by the repository as `LocalDateTime.now(ZoneOffset.UTC)`, matching existing UTC rows. `CURRENT_TIMESTAMP` and `LOCALTIMESTAMP` rejected (session or local time zone). Tested by bracketing | 6.2 step 7, 8, 11.1, 11.2, 13 D-5, 16 rows 2, 8, 35 |
| DR-006 | Low | **Fixed.** Fingerprint over a length-prefixed UTF-16 code-unit encoding with a version byte (D-17); injective, including for U+0000 and lone surrogates. `NoteServiceTest` covers the former collision. Compatibility side effect recorded as R-12 | 5, 6.2 step 6, 8, 11.2, 13 D-17, 14 R-12, 16 rows 10, 36 |
| DR-007 | Low | **Fixed (decided).** Format (Cf) and ISO control (Cc) characters count as blank alongside whitespace and space separators; they remain allowed inside visible content. Limitation (U+3164) documented. Cases added to `NoteRequestValidationTest` | 1, 5, 7 (Validation rules), 9, 11.2, 13 D-16, 14 R-2, 15 REQ-025, 16 rows 6, 40 |
| DR-008 | Low | **Fixed.** Logging policy D-18: database exceptions logged by class names, SQL state and error code only; no bodies or note text; handled client errors not logged; no framework DEBUG logging. `GlobalExceptionHandlerTest` checks with a sentinel via `OutputCaptureExtension` | 5, 6.6, 9 (Logging), 10, 11.2, 13 D-18, 16 rows 17, 21, 39 |
| DR-009 | Medium (planner condition) | For the implementation planner. Referenced in R-1 and 11.4 (non-browser suite before browser suite). No architecture change | 11.4, 14 R-1 |
| DR-010 | Low | **Fixed.** Real-data safeguard D-19: no stage starts the app against `./data/notes-v2` without explicit user approval; tests use in-memory or `@TempDir` DBs only; user-performed backup recommended before the first manual start | 8, 9, 11.2, 11.4, 12, 13 D-19, 16 rows 27, 29 |
| DR-011 | Low | **Fixed.** Determinism rules 11.1: no sleeps, bounded awaits with timeouts, scheduling-independent concurrency assertions, warm-up plus fixed iterations with assertion on the maximum and raw timings recorded, bracketing for time values | 11.1, 11.2, 14 R-6, R-8, 15 REQ-030, 16 rows 34, 35 |
| DR-012 | Low | **Fixed.** D-13 reworded and section 11.3 added: Chromium is additional evidence only; Chrome and Edge count only when their own channel ran, otherwise reported as skipped | 3, 11.2, 11.3, 13 D-13, 14 R-5, 15 REQ-034, 16 row 47 |
| DR-013 | Informational | No change. Deletion of `JsonConfig.java` and `StrictJsonTest.java` stays a Gate 2 approval; behaviour change noted in D-8 | 13 D-8 |
| DR-014 | Low | **Fixed.** The `DataIntegrityViolationException` -> 400 mapping is removed; integrity violations surface as 500 (D-15). `GlobalExceptionHandlerTest` checks 500 without SQL detail; repository-level backstop tests stay in `JdbcNoteRepositoryTest` | 6.6, 10, 11.2, 13 D-15, 15 REQ-031, 16 rows 17, 39 |
| DR-015 | Informational | No architect action (orchestrator may tidy upstream wording). Noted in 0 and R-11 | 0, 14 R-11 |
| DR-016 | Informational | Positive verification; no change | none |
| DR-017 | Informational | For the planner. Referenced in the section 16 introduction (matching content is acceptable when written against REQ IDs) | 16 |

### 17.3 Open items for Gate 2 (user decisions)

1. Confirm D-4 option (a): mandatory `Idempotency-Key` on create.
2. Approve keeping `LocalRequestFilter` as a retained security control (D-7).
3. Approve the deletions `M/ClockConfig.java` (D-5), `M/web/JsonConfig.java` and `T/web/StrictJsonTest.java` (D-8, DR-013).
4. Approve the new file `M/model/NoteSummary.java` (D-6).
5. Approve the section 16 dispositions file by file through `05-plan.md`.
6. Note the behaviour changes: 415 instead of 400 (D-9), loose JSON coercion (D-8), invisible-only values rejected as blank (D-16; the user may choose option (b) instead), fingerprint encoding change and its R-12 side effect (D-17).
