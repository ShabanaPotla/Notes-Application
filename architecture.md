---
run_id: "20261201-133702"
stage: architecture
agent: architect
status: submitted
inputs:
  - docs/runs/20261201-133702/01-requirements.md
  - docs/runs/20261201-133702/02-analysis.md
  - docs/runs/20261201-133702/state.json
  - pom.xml and src/ (read-only inspection, commit 2b63583)
iteration: 1
created: "2026-12-01"
---

# Architecture: Notes Application (baseline of the existing implementation)

Status: submitted for design review. NOT approved. Approval happens at Gate 2 by the user.

Gate 1 check: `state.json` records `gate1: approved` by the user (2026-12-01), Q-012 answered "enhancement of existing implementation, no specific delta named, do not invent features". Assumptions A-001 to A-009 stand as unconfirmed defaults.

Scope note: this document describes what the code in commit `2b63583` does (read-only inspection, no build or test was run in this stage) and maps it to REQ IDs. The enhancement delta is not named by the user, so no feature is invented. Section 14.2 lists the only items proposed, all optional and all for Gate 2. The root `architecture.md` (previous run) is not touched.

## 1. Architecture overview

A single-process, single-user, local web application. One JVM serves a static HTML/CSS/JS frontend and a JSON REST API from the JDK built-in HTTP server, bound to 127.0.0.1. Notes are stored in an embedded H2 database (file mode by default). There is no framework, no authentication and no network exposure beyond loopback (REQ-026, REQ-027, A-003, A-004).

## 2. Architecture style

Layered monolith with a thin JSON API and a static single-page frontend:

Frontend (browser) -> Web layer -> Service layer -> Repository interface -> JDBC/H2.

Dependencies point inward only: `web` depends on `service`; `service` depends on `persistence.NoteRepository` (interface) and `validation`; `persistence` depends on `model` and `config`. `NotesApplication` is the composition root (manual constructor wiring, no DI framework). This separation of UI, request handling, validation and persistence is the evidence for REQ-022.

## 3. Technology stack

| Concern | Choice (existing) | Reason / note | REQ |
|---|---|---|---|
| Language | Java, release 26 (pom `maven.compiler.release`) | Preserved, not changed (A-002) | REQ-027, REQ-028 |
| Build | Maven; maven-compiler-plugin 3.15.0, maven-surefire-plugin 3.5.4 | Existing | REQ-027, REQ-028 |
| HTTP server | `com.sun.net.httpserver` (JDK), fixed pool of 8 daemon threads | No framework needed for 5 operations; avoids new dependency (A-003) | REQ-027, REQ-028 |
| JSON | Gson 2.15.0 | Already declared | REQ-028 |
| Database | H2 2.5.252, runtime scope, JDBC with prepared statements | Required by source; file-based (A-004) | REQ-018, REQ-027 |
| Frontend | Static `index.html`, `style.css`, `app.js` (plain JS, no libraries) | Source mandates HTML/CSS/JS | REQ-027 |
| Tests | JUnit Jupiter 5.14.4 | Existing (A-008) | REQ-025 |

No new framework, dependency or Java version change is proposed.

## 4. Component diagram (textual)

```
Browser (index.html + app.js + style.css)
   |  HTTP on 127.0.0.1:<port>   (JSON; Idempotency-Key header on POST)
   v
NotesServer  (HttpServer, 8-thread pool, loopback only)
   |-- context "/"          -> StaticResourceHandler -> RequestGuard.checkHost, SecurityHeaders
   |-- context "/api/notes" -> NotesApiHandler
   |        uses RequestGuard (Host, Origin, Content-Type, Idempotency-Key, body cap)
   |        uses Json (strict parse/serialize), ErrorMapper (exception -> error envelope)
   v
NoteService  (validate, then delegate)
   |-- NoteValidator (trim, mandatory, limits in code points)
   v
NoteRepository (interface) <- JdbcNoteRepository (PreparedStatements, one connection per operation)
   v
Database (JDBC URL, schema creation, SHUTDOWN) -> H2 file ./data/notebook(.mv.db)

NotesApplication = composition root and shutdown order (server, then database)
Main             = startup, system properties via AppConfig, shutdown hook
AppConfig        = port, db path, limits (single source of limits)
```

## 5. Component responsibilities

| Component | Responsibility | REQ |
|---|---|---|
| `Main` | Reads config, opens file database, starts app, registers shutdown hook, sets 30 s request/response time bounds, exits 1 on startup failure | REQ-021, REQ-026 |
| `AppConfig` | Port (default 8080), DB path (default `./data/notebook`), limits 100 and 2000 code points, 32 KiB body cap; rejects invalid port/path | REQ-014, REQ-018, REQ-021 |
| `NotesApplication` | Wires layers; closes DB if startup fails; stop = drain server then close DB | REQ-021, REQ-022 |
| `NotesServer` | Binds loopback, registers two contexts, owns executor | REQ-026 |
| `NotesApiHandler` | Exact-match routing; per-method guard calls; maps result to 200/201/204; catch-all to `ErrorMapper` | REQ-001 to REQ-013, REQ-021 |
| `RequestGuard` | Host allow-list, Origin check on writes, JSON content type, idempotency key format, bounded body read | REQ-003, REQ-021 (hardening is outside source, see Q-014) |
| `Json` / `NoteRequest` | Strict request parsing, response and error serialization | REQ-021 |
| `ErrorMapper` | Single error envelope: 400 validation or malformed, 404, 409, 503, 405/413/415/403, 500; logs type and top frames only | REQ-010, REQ-013, REQ-015, REQ-021 |
| `SecurityHeaders` | The only response writer; CSP, nosniff, `Cache-Control: no-store` on API | Security, REQ-007 |
| `StaticResourceHandler` | Serves the three static files from the classpath | REQ-019 |
| `NoteService` | Validates before persistence; maps absent record to `NotFoundException` | REQ-010, REQ-013, REQ-014, REQ-016 |
| `NoteValidator` | Rejects null/empty/whitespace; trims; enforces limits; reports every invalid field | REQ-014, REQ-015 |
| `NoteRepository` / `JdbcNoteRepository` | CRUD in H2; list ordered `created_at DESC, id DESC`; idempotent create in one transaction; retry on lock timeout then `ServiceBusyException` | REQ-003, REQ-004, REQ-007, REQ-018 |
| `Database` | JDBC URL (file or named in-memory), `CREATE TABLE IF NOT EXISTS`, `SHUTDOWN` on close | REQ-018 |
| `PayloadHash` | Hash of trimmed input to detect key reuse with different content | REQ-003 |
| `app.js` | Renders list (empty message), detail panel, create/edit form, per-field errors, success/error messages, `window.confirm` before delete, disables submit while in flight, one idempotency key per form session | REQ-002, REQ-005 to REQ-009, REQ-011, REQ-012, REQ-015, REQ-017 |

## 6. Data flow

- Create: form submit -> `POST /api/notes` with `Idempotency-Key` -> guard (host, origin, type, key, size) -> parse -> `NoteService.create` -> validate/trim -> `createIdempotent` (insert note and key row in one transaction) -> 201 with note, or 200 with the original note on a same-key same-payload replay, 409 on same key different payload -> UI shows "Note created.", resets form (new key), reloads list.
- List: `GET /api/notes` -> `findAll` -> JSON array newest first -> UI renders entries or the empty message.
- View: `GET /api/notes/{id}` -> detail panel (title, description, timestamps) (Q-011 resolved by design as a panel).
- Update: `GET` to prefill, then `PUT /api/notes/{id}` -> validate -> `UPDATE` -> 200, or 404 if no row; validation failure leaves the stored row untouched and the form keeps the user's input.
- Delete: UI confirm -> `DELETE /api/notes/{id}` -> 204, or 404; list reloaded.
- Startup: `Main` -> `AppConfig` -> `Database.file` (creates schema) -> `NotesApplication.start`.

## 7. API and integration design

| Method and path | Success | Errors |
|---|---|---|
| `GET /api/notes` | 200 array | 403 host |
| `POST /api/notes` | 201 (200 replay) | 400 validation/malformed/missing key, 403, 409, 413, 415, 503 |
| `GET /api/notes/{id}` | 200 | 404 |
| `PUT /api/notes/{id}` | 200 | 400, 403, 404, 413, 415 |
| `DELETE /api/notes/{id}` | 204 | 403, 404 |
| other method on these paths | n/a | 405 with `Allow` |
| `GET /`, static files | 200 | 403 host, 404 |

Error envelope: `{"error":{"code","message","fields"?}}`. Field-level messages are keyed `title` and `description`. Note JSON: id, title, description, createdAt, updatedAt (A-006). External integrations: none at runtime (no Confluence, GitHub or third-party service). Confluence and GitHub are SDLC-pipeline integrations only and are outside the product.

## 8. Data storage design

H2 file database `./data/notebook.mv.db` (A-004), `DB_CLOSE_DELAY=-1`, closed with `SHUTDOWN`. One connection per operation.

- `note(id BIGINT auto PK, title VARCHAR(200), description VARCHAR(4000), created_at, updated_at TIMESTAMP(3) WITH TIME ZONE)` with CHECK constraints for non-blank title and description (defence in depth for REQ-014/REQ-016). Column sizes are twice the code-point limits because H2 counts UTF-16 units.
- `idempotency_key(key_value VARCHAR(64) PK, payload_hash, note_id FK ON DELETE CASCADE, created_at)` (REQ-003).

No migrations framework; schema creation is `IF NOT EXISTS`. Observation: a future column change would need a migration approach (see risk R-3).

## 9. Security architecture

Trust boundary: the local machine only. Controls present in code:

- Loopback-only bind (127.0.0.1); Host header allow-list (DNS rebinding); Origin check on POST/PUT/DELETE (cross-site writes).
- Content-Type must be `application/json` on bodies; 32 KiB body cap including chunked bodies; strict JSON parsing.
- Parameterized SQL only; DB path validated against `;` and `"`.
- Frontend writes user text with `textContent` only (no `innerHTML`); CSP `script-src 'self'`, `frame-ancestors 'none'`, nosniff, no-store on API.
- Logs omit note content and stack message text; no credentials exist or are stored.

These hardening controls are not in the source (Q-014, default: keep as is, not elevated to requirements). No authentication by design (REQ-026). Pipeline rules (no secrets, no `.env` or `.mcp.json` commits) are unaffected.

## 10. Error handling

Single `ErrorMapper` path; `NotesApiHandler` catches every exception so the server keeps serving (REQ-021). Validation reports all failing fields at once (REQ-015). Not found for update and delete behaves identically with the same 404 and message (REQ-010, REQ-013, A-007). Lock timeouts retry then return 503. Unexpected errors return a generic 500. The UI shows a generic message and preserves input on failure (REQ-017); startup failure logs and exits 1.

## 11. Testing architecture

JUnit 5, deterministic: in-memory H2 with unique names, `TestClock`, `FakeNoteRepository` for service tests, an ephemeral port (`TestApp`) for HTTP integration tests, no external services (REQ-025). Existing test classes by layer: `NoteValidatorTest`, `AppConfigTest`, `NoteServiceTest`, `DatabaseTest`, `JdbcNoteRepositoryTest`, `JdbcNoteRepositoryIdempotencyTest`, `IdempotencyConcurrencyTest`, `JsonTest`, `ErrorMapperTest`, `RequestGuardTest`, `StaticResourceHandlerTest`, `NotesApiIntegrationTest` (covers CRUD, validation, 404, 405, 413, 415, malformed JSON, idempotency, host/origin, headers), `NotesApplicationTest`, `PersistenceRestartTest` (A-004).

Test execution results are NOT claimed here: no build was run in this stage. Old files in `target/surefire-reports` exist but are not evidence for this run. Verification stage must run `mvn test` and record the real output.

## 12. Deployment considerations

Local only: `mvn` build, run `org.example.Main` with optional `-Dnotebook.port` and `-Dnotebook.db.path`; open `http://localhost:8080/`. Data directory `./data` is created by H2 and should stay out of Git. JDK 26 availability on the machine is unverified. Only one process may open the same H2 file (H2 file lock). No packaging, container or cloud target (out of scope, REQ-026).

## 13. Architectural decisions

| ID | Decision | Rationale | REQ |
|---|---|---|---|
| AD-1 | JDK HTTP server, no framework | Avoids unapproved dependency; sufficient scope | REQ-027, REQ-028 |
| AD-2 | Layered web/service/repository with repository interface | Testability, modularity | REQ-022, REQ-025 |
| AD-3 | H2 file mode | Survives restart | REQ-018 |
| AD-4 | Server-side validation plus DB CHECK, trimmed, limits in code points, one config source | Invalid data never stored | REQ-014, REQ-016 |
| AD-5 | Idempotency-Key plus payload hash for duplicate prevention; identical content from separate requests allowed | Matches A-005 | REQ-003 |
| AD-6 | Newest-first order, id and timestamps | A-006 | REQ-004 |
| AD-7 | Single error envelope and mapper | Consistent errors, no crashes | REQ-010, REQ-013, REQ-021 |
| AD-8 | Detail view as a panel on the same page; delete confirmation via `window.confirm` | Q-011 design choice; simple UI | REQ-006, REQ-011, REQ-019 |
| AD-9 | Request hardening kept (host, origin, CSP, caps) | Low cost, consistent with local scope; not source-required (Q-014) | REQ-021, REQ-023 |
| AD-10 | Java 26 and dependencies unchanged | CLAUDE.md rule | REQ-028 |

## 14. Risks, trade-offs and proposals

### 14.1 Risks and trade-offs

| ID | Item |
|---|---|
| R-1 | Java 26 may not be installed locally or in CI; build not verified (A-002). |
| R-2 | Delete confirmation is client-side only; direct API calls can delete without confirmation. Acceptable for a single local user; REQ-023 beyond confirmation is undefined (Q-010). |
| R-3 | No schema migration mechanism; schema evolution would need approval. |
| R-4 | Update is last-write-wins (no version check). Not required for a single user. |
| R-5 | Hardening code (AD-9) is unrequested scope and adds maintenance; kept because it exists and is tested. |
| R-6 | REQ-020 (2 s), REQ-019 (usability) and REQ-024 (browsers) have no automated or documented evidence in the repo (the only timing in tests is a 20 s concurrency timeout). Dataset size undefined (Q-009). |
| R-7 | H2 file lock: a second instance on the same path fails at startup. |

### 14.2 Gaps found and proposals for Gate 2

No functional gap against REQ-001 to REQ-018 was found by inspection (not verified by execution). No new feature, endpoint, dependency, Java or pom change is proposed. Optional, test and documentation only, to be accepted or dropped at Gate 2:

| ID | Proposal | Traces to |
|---|---|---|
| P-1 | Add one deterministic test asserting create, list, get, update and delete each finish within 2 s against in-memory H2 (small dataset, generous but fixed bound; dataset size to be confirmed, Q-009). Uses existing JUnit only. | REQ-020, REQ-025 |
| P-2 | Add a short manual browser checklist (Chrome, Edge, Firefox current stable) to the verification stage output; no code. | REQ-024, REQ-019 (A-009) |
| P-3 | Record in the PR package that Host/Origin/CSP/body-cap hardening is retained by decision AD-9 pending Q-014. | REQ-021, REQ-023 |

If the user names a different enhancement delta, the architecture must be revised before planning.

## 15. Requirement traceability

| REQ | Architecture elements |
|---|---|
| REQ-001 | `app.js` form, `POST /api/notes`, `NotesApiHandler.create`, `NoteService.create` |
| REQ-002 | `app.js` message "Note created." and `loadList` |
| REQ-003 | `RequestGuard.requireIdempotencyKey`, `JdbcNoteRepository.createIdempotent`, `idempotency_key` table, UI in-flight disable and per-form key (AD-5) |
| REQ-004 | `GET /api/notes`, `findAll` ordering, `renderList` |
| REQ-005 | `empty-message` in `renderList` |
| REQ-006 | `GET /api/notes/{id}`, detail panel (AD-8) |
| REQ-007 | `loadList` after each change, `Cache-Control: no-store` |
| REQ-008 | Edit button, `startEdit` prefill, `PUT` |
| REQ-009 | `NoteService.update`, `JdbcNoteRepository.update`, "Note updated." |
| REQ-010 | `NoteService.update` to `NotFoundException`, `ErrorMapper` 404 |
| REQ-011 | `deleteNote` with `window.confirm` |
| REQ-012 | `DELETE`, `JdbcNoteRepository.delete`, "Note deleted." |
| REQ-013 | `NoteService.delete` to `NotFoundException`, 404 |
| REQ-014 | `NoteValidator`, DB CHECK constraints |
| REQ-015 | `ValidationException.fields`, `showFieldErrors` |
| REQ-016 | Validate-before-persist in `NoteService`; failed requests never reach repository |
| REQ-017 | Form not reset on 400; resubmission allowed |
| REQ-018 | `Database`, `JdbcNoteRepository`, file mode (A-004) |
| REQ-019 | Single-page UI (P-2 proposes evidence) |
| REQ-020 | Local embedded stack; no evidence yet (R-6, P-1) |
| REQ-021 | `NotesApiHandler` catch-all, `ErrorMapper`, `RequestGuard` |
| REQ-022 | Layering in sections 2 and 5 |
| REQ-023 | Delete confirmation, validate-before-persist, CHECK constraints |
| REQ-024 | Standard HTML/CSS/JS, no framework (P-2 proposes evidence) |
| REQ-025 | Section 11 |
| REQ-026 | Loopback bind, no authentication, no external integrations |
| REQ-027 | Section 3 |
| REQ-028 | Section 3, AD-10; pom.xml not modified |

## 16. Approval

- Status: submitted
- Design review: pending (`design-reviewer`)
- Gate 2 user approval: PENDING (not approved)
- Next agent: design-reviewer
