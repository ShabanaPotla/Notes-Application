---
run_id: "20261124-191246"
stage: architecture
agent: architect
status: draft
inputs:
  - docs/runs/20261124-191246/01-requirements.md
  - docs/runs/20261124-191246/02-analysis.md
  - docs/runs/20261124-191246/04-design-review.md
  - pom.xml
  - CLAUDE.md
  - .claude/rules/
iteration: 3
created: "2026-11-25"
---

# Architecture: Notes Application

Status: iteration 3 (Gate 2b decisions applied, section 17). Iteration 2 was design-reviewed (approved with conditions). The iteration 3 changes are user-directed decisions (Gson, exact versions, column sizes), not a new review verdict. Gate 2 and Gate 2b are approved by the user. Gate 1 is recorded as approved in state.json; assumptions A-001..A-009 are used as written.

## 1. Overview

A single-user, local web application. A browser loads a static HTML/CSS/JavaScript page from a Java process that also exposes a small JSON API for notes CRUD. Notes are stored in a file-based H2 database (A-004). The Java process uses the JDK (`com.sun.net.httpserver`, JDBC, `java.net.http` in tests) plus two runtime libraries: the H2 driver and Gson. No web framework, no ORM (A-003, REQ-027, REQ-028). JSON handling uses Gson 2.15.0 behind a thin strict adapter (`Json`), a user decision at Gate 2 (D-04, section 12).

Existing state: `pom.xml` has Java 26 (source/target) and zero dependencies (the approved set in section 12 is applied by TASK-003); `src/main/java/org/example/Main.java` is IntelliJ boilerplate. No commit exists yet. Nothing else exists to preserve.

## 2. Architecture Style

Layered, single-process monolith with a thin REST-style JSON API and a static single-page UI. Dependencies point one way: `web -> service -> repository -> database`. Layers are plain classes with constructor injection (no DI framework). This directly serves REQ-022 (separation of UI, request handling, validation, persistence) without over-engineering.

## 3. Technology Stack

| Technology | Purpose | Reason | Approval status |
|---|---|---|---|
| Java 26 (existing) | Backend | Existing pom.xml, A-002; JDK 26.0.2 and `jdk.httpserver` verified locally | Existing |
| JDK `com.sun.net.httpserver.HttpServer` | HTTP server, static files, JSON API | Supported exported API of module `jdk.httpserver`; no dependency (A-003) | No approval needed |
| Gson (`com.google.code.gson:gson` **2.15.0**, compile scope) | Parse and write JSON through the strict `Json` adapter | User decision at Gate 2 replacing the hand-written codec (D-04, R-04). Gson is lenient by default, so strictness is enforced by the adapter (section 5) | Approved (Gate 2 / 2b); version verified by TASK-002 |
| JDBC (`java.sql`) with `PreparedStatement` | Persistence access | In JDK; prevents SQL injection | No approval needed |
| H2 (`com.h2database:h2` **2.5.252**, runtime) | File-based database (REQ-018, REQ-027) | Required by source; verified on JDK 26.0.2 by TASK-002 | Approved (Gate 2b) |
| HTML5/CSS/vanilla JavaScript (no build step) | UI (REQ-027) | Simple UI, no npm toolchain | No approval needed |
| JUnit Jupiter (`org.junit.jupiter:junit-jupiter` **5.14.4**, test scope) | Tests (A-008, REQ-025) | Decided assumption; JUnit 6 would deviate from A-008 and is not proposed | Approved (Gate 2b) |
| `java.net.http.HttpClient` | API integration tests | In JDK; no REST test library | No approval needed |
| Maven | Build (REQ-027) | Existing | Existing |
| `maven-compiler-plugin` **3.15.0**, `maven-surefire-plugin` **3.5.4**, property `maven.compiler.release` = **26** (replaces `maven.compiler.source`/`target`) | Compile and run tests on Java 26 | Verified by TASK-002 (`mvn compile` and `mvn test` exit 0; no javac system-modules warning) | Approved (Gate 2b) |

Explicitly not used: Spring/Javalin/Jetty, Mockito, Jackson, connection pool, migration tool, frontend framework. The dependency list is exactly: H2 2.5.252 (runtime), Gson 2.15.0 (compile), JUnit Jupiter 5.14.4 (test), plus the two pinned plugins. No other dependency may be added without a new approval.

## 4. Architecture Diagram

```mermaid
flowchart LR
  B[Browser: index.html + app.js + style.css] -->|HTTP JSON, 127.0.0.1| S[HttpServer]
  S --> RG[RequestGuard: Host check on every request]
  RG --> SH[StaticResourceHandler]
  RG --> AH[NotesApiHandler]
  AH --> J[Json codec]
  AH --> SV[NoteService]
  SV --> V[NoteValidator]
  SV --> R[NoteRepository interface]
  R --> JR[JdbcNoteRepository]
  JR --> DBC[Database: URL, schema, close]
  DBC --> DB[(H2 file: ./data/notebook)]
  AH --> EM[ErrorMapper]
```

Package layout (under existing base package `org.example`, preserving the current convention):

```
org.example.Main                       entry point (replaces boilerplate)
org.example.notes.config   AppConfig
org.example.notes.web      NotesServer, NotesApiHandler, StaticResourceHandler, RequestGuard, Json, ErrorMapper
org.example.notes.service  NoteService
org.example.notes.validation NoteValidator, ValidationException
org.example.notes.model    Note, NoteInput (records), NotFoundException, ConflictException
org.example.notes.persistence NoteRepository, JdbcNoteRepository, Database
src/main/resources/static  index.html, app.js, style.css
```

Package granularity is a plan-level choice: `validation` may be folded into `service` by the planner without changing any interface (design review F-11).

## 5. Components and Responsibilities

| Component | Responsibility | REQ |
|---|---|---|
| Static UI (`index.html`, `app.js`, `style.css`) | Notes list, inline detail panel, one create/edit form, delete via `window.confirm`, message area, empty-list message; re-fetches list after each change; after an update re-fetches the note shown in the detail panel, and closes the panel if the shown note was deleted; keeps form input after validation failure; generates idempotency key; disables submit while in flight; on `409` generates a fresh key (section 10) | REQ-001,002,004-009,011,015,017,019,023 |
| `Main` / `AppConfig` | Read config (`notebook.port` default 8080, `notebook.db.path` default `./data/notebook`), resolve the DB path to an absolute path, reject paths containing `;` or `"`, log the resolved path, wire components, register the JVM shutdown hook, start server, fail fast with non-zero exit on startup error | REQ-021,026 |
| `NotesServer` | Create `HttpServer` bound to `InetAddress.getByAddress(new byte[]{127,0,0,1})` (explicit IPv4 loopback, not `getLoopbackAddress()`), fixed small thread pool, register two contexts (`/api/notes`, `/`) whose handlers perform exact-match routing (section 7); `stop()` ends the server, then the owner calls `Database.close()` | REQ-026 |
| `StaticResourceHandler` | Serve three whitelisted classpath resources only (no filesystem path mapping); `GET` only; security headers | REQ-027 |
| `RequestGuard` | Applied to every request on both contexts, including static files: exact Host check; Origin check on writes; media-type check on writes; bounded body read (32 KB on the stream); method check | REQ-021,023,026 |
| `NotesApiHandler` | Exact-match routing by method and path, extract id, call service, build JSON response and status; always closes the exchange in `finally`; `Cache-Control: no-store` on API responses | REQ-001..013 |
| `Json` | Thin adapter over Gson 2.15.0. Parsing reads with `JsonReader` in strict mode (`Strictness.STRICT`) and the adapter checks structure itself: top level is exactly one JSON object; every value is a JSON string (rejects nesting, arrays, numbers, booleans, null); duplicate keys rejected (Gson alone would keep the last); unknown fields rejected (only `title` and `description` allowed); missing fields reported as missing; trailing data after the object rejected (reader must be at `END_DOCUMENT`); BOM, unpaired surrogates and `\u0000` rejected. Input is already capped at 32 KB by `RequestGuard`, and nesting is rejected at the first nested token, so depth is bounded. Requests are never bound reflectively (`Gson.fromJson` into a class is not used), so Gson lenient number and unknown-field mapping never applies. Output uses Gson writing for `Note` and the error envelope (the UI uses `textContent`, so no reliance on HTML escaping) | REQ-021 |
| `ErrorMapper` | Map domain exceptions and unexpected errors to one error envelope and status | REQ-010,013,015,021 |
| `NoteValidator` | Trim with `String.strip()`; reject `isBlank()` values; enforce 100/2000 limits counted in code points (A-001); return per-field messages | REQ-014,015,016 |
| `NoteService` | Orchestrate validate-then-persist; no DB call when validation fails; throw `NotFoundException` for update/delete of unknown id | REQ-003,009,010,012,013,016 |
| `NoteRepository` + `JdbcNoteRepository` | CRUD with `PreparedStatement`; transactional create with idempotency key and replay lookup; `UPDATE`/`DELETE` row-count drives Not Found | REQ-003,018 |
| `Database` | Build the JDBC URL with `DB_CLOSE_DELAY=-1`; hand out a new connection per operation; create schema if missing at startup; `close()` issues `SHUTDOWN` (section 8) | REQ-018 |

## 6. Data Flow

Create: user submits form; `app.js` sends `POST /api/notes` with `Idempotency-Key` and JSON body; `RequestGuard` checks; `Json` parses; `NoteService` calls `NoteValidator` (400 on failure, nothing stored); `JdbcNoteRepository` inserts note and key in one transaction; handler returns `201` with the note; UI shows success message and re-fetches `GET /api/notes`.

Read: `GET /api/notes` (newest first) and `GET /api/notes/{id}`; the UI re-fetches after every create, update and delete so displayed data equals stored data (REQ-007). If the detail panel is open, an update re-fetches that note (`GET /api/notes/{id}`) and a delete of that note closes the panel (REQ-007 "any detail display").

Update: `PUT /api/notes/{id}`; validate first (invalid update never reaches the database, REQ-016), then `UPDATE ... WHERE id=?`; 0 rows means 404.

Delete: UI asks `confirm()`; cancel sends nothing (REQ-011). Confirm sends `DELETE /api/notes/{id}`; 0 rows means 404.

## 7. API and Integration Design

No external integrations. Base path `/api/notes`, JSON UTF-8, all API responses `Content-Type: application/json; charset=utf-8` and `Cache-Control: no-store`.

| Method and path | Request | Success | Errors |
|---|---|---|---|
| `POST /api/notes` | Headers `Content-Type: application/json` (parameters such as `; charset=utf-8` allowed), `Idempotency-Key` (required); body `{"title","description"}` | `201` note, `Location: /api/notes/{id}`; replay of same key and same payload returns `200` with the original note | `400` VALIDATION_FAILED / MALFORMED_REQUEST / MISSING_IDEMPOTENCY_KEY, `409` IDEMPOTENCY_KEY_REUSED (same key, different payload), `413`, `415`, `503` SERVICE_BUSY (lock timeout, section 10) |
| `GET /api/notes` | none | `200` array, newest first | `500` |
| `GET /api/notes/{id}` | none | `200` note | `404` NOT_FOUND |
| `PUT /api/notes/{id}` | JSON body as above | `200` updated note | `400`, `404`, `413`, `415` |
| `DELETE /api/notes/{id}` | none | `204` | `404` NOT_FOUND |

Routing is exact match, implemented inside the handler because `HttpServer` contexts match by path prefix: `/api/notes` and `/api/notes/{digits}` are the only API paths. `/api/notesfoo`, `/api/notes/` (trailing slash), `/api/notes/1/x` and any other unknown `/api/` path return `404`. A non-numeric or out-of-range `{id}` is `404` NOT_FOUND (same as nonexistent). An unsupported method on a known path (including `HEAD` and `OPTIONS`) returns `405` with `Allow`. The static context (`/`) serves only `GET` for `/`, `/index.html`, `/app.js`, `/style.css` (`/` maps to `index.html`); every other path is `404` and other methods are `405`. Success message text is composed by the UI (A-007).

Note JSON: `{"id":1,"title":"...","description":"...","createdAt":"2026-11-25T10:15:30.123Z","updatedAt":"..."}` (A-006).

Error envelope for every non-2xx API response:

```
{"error":{"code":"VALIDATION_FAILED","message":"Please correct the highlighted fields.",
          "fields":{"title":"Title is required.","description":"Description must be at most 2000 characters."}}}
```
`fields` is present only for validation errors (REQ-015). NOT_FOUND message: "Note not found." for both update and delete (REQ-010, REQ-013, A-007).

Server HTTP behaviour: the JDK `HttpServer` has no default request-read timeout, so a stalled client could hold one of the fixed pool threads. `Main` sets the JDK's server timeout system properties before creating the server where they exist (exact names and values are confirmed in plan task 1 and recorded in the implementation notes); if they cannot be confirmed, the limit is documented as an accepted localhost-only risk. The 32 KB cap is enforced while reading the request stream (works for chunked bodies without `Content-Length`), not only from the `Content-Length` header. Every handler closes the exchange in a `finally` block.

## 8. Data Storage Design

H2 embedded, file mode: `jdbc:h2:file:<absolute-path>;DB_CLOSE_DELAY=-1`. Default `./data/notebook` (explicit relative form, required by H2 2.x) is resolved to an absolute path at startup and logged, so running from another working directory is visible rather than silent. Resolved paths containing `;` or `"` are rejected so `notebook.db.path` cannot inject H2 URL settings. Default location produces `data/notebook.mv.db`. Tests use `jdbc:h2:mem:<unique-name>;DB_CLOSE_DELAY=-1`. No H2 server, no `AUTO_SERVER`, single JVM only.

### Connection lifecycle (design review F-01)

- `DB_CLOSE_DELAY=-1` is set in both modes. Without it an in-memory database is destroyed when its last connection closes, and a file database is closed and reopened (MVStore reload) around every operation. With it, the database stays open for the lifetime of the JVM or until an explicit `SHUTDOWN`.
- `Database` opens a new JDBC connection per operation (try-with-resources). Per-operation connections are kept because create uses a transaction (`autoCommit=false`, commit or rollback) and one shared connection would mix transactions across the server's pool threads. With `DB_CLOSE_DELAY=-1` opening a connection on the already-open database is cheap.
- `Database.close()` executes `SHUTDOWN` on a connection (closes a file database cleanly and flushes it; discards an in-memory database) and is idempotent. A file database is also closed at JVM exit by H2, but the explicit close makes the shutdown deterministic.
- `Main` registers a JVM shutdown hook that stops the `HttpServer` (short grace period), then calls `Database.close()`.
- Tests: every test that creates a `Database` closes it in teardown (`@AfterEach`), so unique in-memory names are released. The persistence-across-restart test sequence is: start server A on a temp-directory file database, create a note, stop server A, call `Database.close()` on A, start server B on the same file, list, assert the note is present, stop and close B.

### Schema

```sql
CREATE TABLE IF NOT EXISTS note (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  title       VARCHAR(200)  NOT NULL,  -- validator limit: 100 code points
  description VARCHAR(4000) NOT NULL,  -- validator limit: 2000 code points
  created_at  TIMESTAMP(3) WITH TIME ZONE NOT NULL,
  updated_at  TIMESTAMP(3) WITH TIME ZONE NOT NULL,
  CONSTRAINT note_title_not_blank CHECK (LENGTH(TRIM(title)) > 0),
  CONSTRAINT note_desc_not_blank  CHECK (LENGTH(TRIM(description)) > 0)
);
CREATE TABLE IF NOT EXISTS idempotency_key (
  key_value    VARCHAR(64) PRIMARY KEY,
  payload_hash VARCHAR(64) NOT NULL,
  note_id      BIGINT NOT NULL REFERENCES note(id) ON DELETE CASCADE,
  created_at   TIMESTAMP(3) WITH TIME ZONE NOT NULL
);
```

- Limits per A-001 are enforced in the validator (user-facing messages, authoritative, counted in Unicode code points: 100 and 2000) and again by column size and CHECK constraints (defence in depth, REQ-016, REQ-023). The columns are deliberately wider than the limits (`VARCHAR(200)` and `VARCHAR(4000)`) because H2 counts `VARCHAR(n)` in UTF-16 code units.
- Whitespace semantics: the validator uses `String.strip()` / `isBlank()` (Unicode whitespace). H2 `TRIM` removes only spaces, so the CHECK constraint is weaker than the validator. This is accepted: the CHECK is a backstop, not the rule.
- Stored values are trimmed; limits apply to the trimmed value, counted in code points. **Verified by the TASK-002 smoke test:** H2 2.5.252 counts `VARCHAR(n)` in UTF-16 code units (100 emoji failed in `VARCHAR(100)`, reported length 200). Therefore validation never uses `String.length()`; it counts code points (`codePointCount`). The worst case of 100 supplementary characters is 200 UTF-16 units and 2000 is 4000, which exactly fit `VARCHAR(200)` and `VARCHAR(4000)`. Required tests: validator, repository and API tests with exactly 100 and 2000 supplementary-plane characters (emoji) succeed, and 101 and 2001 are rejected by the validator with a field message.
- Timestamps come from an injected `Clock` (UTC), so tests are deterministic. List order: `ORDER BY created_at DESC, id DESC` (A-006).
- Schema is created with `IF NOT EXISTS` at startup; no migration tool (single table, local app).
- A failed key insert after a note insert consumes an auto-increment id. Gaps in ids are harmless and expected.
- Idempotency key rows are never cleaned up (no requirement; a few bytes per create). The startup 24-hour cleanup from iteration 1 is dropped.
- **.gitignore change needed (approval required, OQ-1 Option A recommended):** add anchored `/data/`, `*.mv.db`, `*.trace.db`. The anchored `/data/` avoids ignoring any other directory named `data` (for example `src/main/resources/data`). `*.lock.db` is dropped (H2 1.x artifact). The current `.gitignore` has none of these. No commit exists yet, so the `.gitignore` edit is the first plan task and verification checks that `git status` shows no database files.

## 9. Security Architecture

| Threat | Control | REQ |
|---|---|---|
| Network exposure | Bind only `127.0.0.1` (explicit address, see `NotesServer`); no CORS headers. `RequestGuard` checks the `Host` header on every request, static files included: exact match of host `localhost` or `127.0.0.1` plus the configured port (blocks DNS rebinding). For tests on port 0 the allowed Host is computed after bind | REQ-026 |
| Cross-site request forgery from other web pages | On `POST`/`PUT`/`DELETE`: `Content-Type` must have media type `application/json` (parameters parsed, so `application/json; charset=utf-8` passes); a plain HTML form cannot send it. If an `Origin` header is present it must equal the server origin exactly; `Origin: null` (sandboxed iframes, some redirects) and any other value are rejected with `403`. Requests without `Origin` (non-browser clients) pass this check by design | REQ-023 |
| XSS (stored) | UI renders note data only with `textContent`/`value`, never `innerHTML`; multi-line description via CSS `white-space: pre-wrap`; headers `Content-Security-Policy: default-src 'self'; script-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'`, `X-Content-Type-Options: nosniff`; no inline scripts or handlers; JSON responses carry the JSON content type and `Cache-Control: no-store` | REQ-021, REQ-023 |
| SQL injection | `PreparedStatement` with bound parameters everywhere; no string-built SQL. The only concatenated value is the validated DB path in the JDBC URL (rejects `;` and `"`) | REQ-018, REQ-021 |
| Oversized or malformed input | Body read capped at 32 KB on the stream (`413`); strict JSON parse; field limits 100/2000; Idempotency-Key limited to `[A-Za-z0-9-]{1,64}` | REQ-014, REQ-021 |
| Path traversal in static serving | Static handler maps URL to a fixed whitelist of classpath resources, not to the filesystem | REQ-021 |
| Information leakage | 500 responses use a generic message; stack traces only in server log; logs hold method, path, status and never note content | REQ-021 |
| Secrets | None required: no auth, no tokens, no credentials in code or config (H2 file mode with default local user) | REQ-026 |
| Accidental commit of personal notes | Anchored `.gitignore` entries (section 8); verification checks `git status`; Gate 3 diff review | REQ-026 |

Accepted residual risk (REQ-026, no authentication): any local process or other local user on the same machine can call the API and read the H2 file. Bind plus Host check only protect against remote hosts and DNS rebinding. The H2 file is unencrypted local data; acceptable for the stated local single-user scope. `localhost` may resolve to `::1` first on Windows; browsers then fall back to `127.0.0.1` with a small delay. The server does not bind `::1`, and the Host check does not accept `[::1]`.

## 10. Error Handling

- One front-controller try/catch in `NotesApiHandler`; `ErrorMapper` converts: `ValidationException` to 400, `NotFoundException` to 404, `ConflictException` to 409, lock timeout to 503, malformed or oversized input to 400/413/415, `SQLException` and anything else to 500 with a generic message. The server thread never dies on a request error, so later requests keep working (REQ-021).
- Validation runs before any repository call; `UPDATE` is a single statement, so a failed update cannot partially overwrite (REQ-016).
- Create runs in one transaction (insert note + insert key); any failure rolls back.
- Not Found is identical for update and delete: 404 NOT_FOUND, "Note not found.", no data change (REQ-010, REQ-013).
- UI: network or 5xx failures show a generic error message and leave the form content intact; 400 shows per-field messages next to fields (REQ-015, REQ-017).
- Startup failures (port in use, database locked or unwritable, rejected DB path) are logged without secrets and the process exits non-zero.

### Idempotency and double-submit guard (REQ-003, A-005)

Two layers:

1. Client: while a create request is in flight the submit button is disabled. `app.js` creates a UUID key when the create form opens or after a successful create, and reuses the same key for every retry and double-click of that attempt. A rejected (400) attempt keeps its key because nothing was stored.
2. Server: `idempotency_key.key_value` is a primary key; the database constraint, not an in-memory check, is the guard, so it is correct under parallel requests.

Server create algorithm (`JdbcNoteRepository`, one fresh connection per attempt):

1. Compute `payload_hash` (below). Start a transaction.
2. `INSERT note`, then `INSERT idempotency_key`. On success, commit and return `201`.
3. A concurrent request with the same key does not necessarily fail immediately: H2 blocks the second key insert until the first transaction commits or rolls back. Outcomes for the loser:
   - First transaction commits: the loser gets SQLState `23505` (unique violation on the key). Roll back (this also removes the loser's note row), close that connection, then run the replay lookup (step 4).
   - Lock wait exceeds the lock timeout: H2 throws a lock-timeout error (SQLState `50200`), which is not `23505`. Roll back and retry the whole create once; if it times out again return `503 SERVICE_BUSY` ("The server is busy, please try again."). It is never treated as a replay.
   - Any other `SQLException`: roll back, `500`.
4. Replay lookup, after the rollback and in a new transaction on a fresh connection (never in the failed transaction): `SELECT` the key row joined to its note. If the stored `payload_hash` equals the request hash, return the stored note with `200`; if it differs, throw `ConflictException` (`409 IDEMPOTENCY_KEY_REUSED`). If no row is found (the note was deleted between the conflict and the lookup), retry the create once.

`payload_hash` definition: lowercase hex SHA-256 over the UTF-8 bytes of `len(title) ":" title len(description) ":" description`, where `title` and `description` are the trimmed values and `len(x)` is the decimal UTF-8 byte length of `x`. Length prefixes mean `("a\nb","c")` and `("a","b\nc")` hash differently. Both sides always hash trimmed values (the validator output), so replay equality is not affected by surrounding whitespace.

Other points:

- Missing or malformed key returns 400 MISSING_IDEMPOTENCY_KEY. Deliberate separate submissions get new keys, so identical title and description entered twice on purpose create two notes (A-005).
- UI on `409`: the user changed the content after a lost response and resubmitted with the old key. The UI generates a fresh key, keeps the form values, and shows "This note was already saved earlier with different content. Check the list, then submit again if you still want to save it." A second submit then creates the note with the new key.
- Accepted limitation: deleting a note cascades its key row. A late retry of a create whose key belongs to an already-deleted note is a new create and recreates the note. This is a small gap against REQ-003 (duplicate protection is for double submit and retry, not for resurrecting deleted notes) and is recorded for the PR package.
- Known limitation, no requirement (design review F-13): two browser tabs editing the same note produce last-write-wins. Recorded for the PR package.

## 11. Testing Architecture

JUnit 5 only, no Mockito, no network, no real clock, no fixed ports (REQ-025). Tests run via `mvn test`. Every test that owns a `Database` or `NotesServer` closes it in teardown (section 8).

| Level | Scope | Key cases |
|---|---|---|
| Unit | `NoteValidator`, `Json` | valid; empty, whitespace-only, missing field per field; exactly 100/2000 and over-limit (101/2001); unicode; 100 and 2000 supplementary-plane characters accepted and 101/2001 rejected (code points, never UTF-16 units); `Json` strictness: nesting, arrays, numbers, booleans, null values, duplicate keys (must not be last-wins), unknown fields, missing fields, trailing data and trailing garbage after a valid object, empty body, non-object top level, BOM, unpaired surrogates, `\u0000`, bad escapes, unterminated string, huge string, deep nesting without crash or hang |
| Unit | `NoteService` with a hand-written in-memory fake repository and fixed `Clock` | validate-before-persist (fake records no call on invalid input); update/delete unknown id throws NotFound; invalid update leaves stored note unchanged |
| Repository | `JdbcNoteRepository` on `jdbc:h2:mem:<unique>;DB_CLOSE_DELAY=-1` | CRUD, newest-first order, 0-row update/delete, idempotent create including same-key replay and different-payload conflict, `payload_hash` length-prefix cases (`("a\nb","c")` vs `("a","b\nc")` differ), 100/2000 emoji round-trip against the real column, SQL special characters stored literally, data survives across operations (guards F-01) |
| API integration | Real `NotesServer` on port 0 plus `java.net.http.HttpClient` and in-memory H2 | all endpoints and status codes in section 7; 404 consistency for PUT and DELETE; 415 (including `application/json; charset=utf-8` accepted), 413 (also with chunked body), 405 (`HEAD`/`OPTIONS`), 400; exact-match routing (`/api/notesfoo`, `/api/notes/`, `/api/notes/1/x` give 404); Host rejection on API and static paths; `Origin: null` and foreign Origin rejected on writes; server still serves after bad requests; `<script>` text round-trips unmodified; security headers (CSP incl. `frame-ancestors`, `nosniff`, `no-store`) present; concurrent same-key test below |
| Concurrency (API) | N threads (for example 8) POST the same key and payload | A `CountDownLatch` start barrier releases all threads together; each thread records its status and note id. Assert: every response is `201` or `200`, exactly one `201`, all responses carry the same note id, and exactly one row exists in `note` and one in `idempotency_key`. A second variant posts the same key with different payloads and asserts one `201` and the rest `409` or `200`, still one row. The test uses no sleeps and a bounded `await` timeout so a hang fails instead of stalling |
| Persistence across restart | Temp-directory file database: start A, create, stop A, `Database.close()` on A, start B on the same file, list | REQ-018 under A-004; restart close-before-reopen sequence as in section 8 |
| Manual | UI in Chrome, Edge, Firefox (A-009) | confirm dialog cancel/accept, double-click create, empty-list message, field messages, form kept after failure, XSS payload displays as text, edit the note shown in the detail panel (panel shows new data), delete the note shown in the detail panel (panel closes), resubmit after a `409` works, operations under 2 s (REQ-019, 020, 024) |

No JavaScript test framework is added (would be an extra toolchain). UI behaviour is verified manually and by API tests, recorded in verification with actual results.

## 12. Deployment Considerations and Gate 2 Approval Items

Local only (REQ-026). Run `org.example.Main` from IntelliJ using the Maven path documented for R-01 (recorded in the run instructions), or via `mvn` once an approved mechanism exists; open `http://localhost:8080`. No packaging, container or hosting. A fat jar/shade plugin is not proposed.

Nothing is added by this document; `pom.xml` and `.gitignore` are unchanged. At Gate 2 and Gate 2b the user approved the following as one set. The exact versions below were verified by the TASK-002 smoke test and approved at Gate 2b; no other version or dependency may be added mid-implementation.

| Item | Change | Note |
|---|---|---|
| Project structure (formerly OQ-2) | Replace boilerplate `org.example.Main`; add `org.example.notes.*`, `src/main/resources/static`, `src/test/java` | REQ-028 |
| H2 driver | `com.h2database:h2` **2.5.252**, runtime scope | Checked against JDK 26.0.2 in TASK-002 |
| JUnit 5 | `org.junit.jupiter:junit-jupiter` **5.14.4**, test scope | A-008 says JUnit 5; not JUnit 6 |
| `maven-surefire-plugin` | **3.5.4** | Older defaults may not run JUnit 5 |
| `maven-compiler-plugin` | **3.15.0**, with `maven.compiler.release` = **26** in place of source/target | Toolchain risk R-01 resolved by TASK-002; the pom change is approved as a set |
| JSON codec | Gson 2.15.0 (approved, pinned), used only through the strict `web/Json` adapter | Decided by the user at Gate 2. See D-04, R-04 |
| `exec-maven-plugin` | Optional, to run with `mvn exec:java` | Skippable: IntelliJ run configuration suffices |
| Gson | `com.google.code.gson:gson` **2.15.0**, compile scope | Replaces the hand-written codec |
| `.gitignore` (OQ-1 Option A) | Add anchored `/data/`, `*.mv.db`, `*.trace.db` | Done in TASK-001 |

Toolchain contingency (replaces former OQ-5): plan task 1 is a toolchain smoke test (`mvn -v`, `mvn compile`, `mvn test` with a placeholder test, pinned plugin versions). Only if it fails does the orchestrator escalate to the user with the actual evidence. Fallback order: newer plugin versions first; Java 25 LTS only with explicit approval (A-002).

Not proposed: shade/jar/assembly plugins, any web framework.

## 13. Architecture Decisions

| Decision ID | Decision | Reason | Trade-offs |
|---|---|---|---|
| D-01 | Layered monolith, constructor injection, no framework | Meets REQ-022 with minimal code; no dependencies (REQ-028) | More hand-written glue than with a framework |
| D-02 | JDK `HttpServer` for static files and API (A-003) | Feasible: it provides contexts, request/response streams, headers, executor; only 5 endpoints. Gaps (exact path routing, JSON, static serving, read timeouts) are small hand-written code | Manual routing and headers; fewer conveniences |
| D-03 | Static resources served from classpath whitelist | Simple, no path traversal | Adding a file needs a code change |
| D-04 | **Gson 2.15.0** behind a thin strict adapter (user decision, Gate 2; supersedes the hand-written codec) | A maintained parser for untrusted input replaces custom parsing code (resolves F-08). Gson is lenient by default (unknown fields ignored, duplicate keys last-wins, numbers coerced), so the adapter reads with a strict `JsonReader` and validates structure itself | One more approved dependency; strictness depends on adapter tests. Only `web/Json` knows Gson |
| D-05 | `Idempotency-Key` header plus DB unique constraint (A-005), with SQLState mapping, defined payload hash and replay-after-rollback (section 10) | Correct under concurrency, survives restart | Extra table and a required header |
| D-06 | Not Found: 404 for update, delete, and bad ids | One consistent behaviour (A-007) | Non-numeric id is not distinguished as 400 |
| D-07 | Validate trimmed values in code points in the validator, plus DB size and CHECK constraints; columns `VARCHAR(200)`/`VARCHAR(4000)` | UX messages plus defence in depth (A-001); H2 counts UTF-16 units (smoke-tested) | Rules in two places; columns wider than the limits; CHECK is weaker than validator (section 8) |
| D-08 | `BIGINT` identity id, UTC timestamps (A-006); show created/updated in UI | Matches A-006 | Timestamps exceed the source stories |
| D-09 | File H2 at `./data/notebook` (resolved to absolute), configurable; `DB_CLOSE_DELAY=-1` in both modes; JDBC connection per operation; explicit `Database.close()` (`SHUTDOWN`) wired to a shutdown hook and test teardown | A-004; transactions need separate connections; no pool dependency; in-memory tests need the database to outlive each connection | Not for multi-user; needs `.gitignore` update; close must be called in tests |
| D-10 | UI is a single page; note view is an inline detail panel (closes Q-011 as a design choice) | Simplest UI (REQ-019) | No deep-linkable note URLs |
| D-11 | Delete confirmation via `window.confirm` | Meets REQ-011 with no code | Native dialog styling |
| D-12 | Server bound to 127.0.0.1 with Host check on all requests, Origin/content-type checks on writes | REQ-026, local-only | Port in use causes startup failure |
| D-13 | Full list returned without pagination | Pagination out of scope | Fine for a personal note count; REQ-020 dataset size open (Q-009) |
| D-14 | No Mockito; hand-written fakes; real server on port 0 for API tests | Deterministic, fewer dependencies, avoids mocking-agent issues on new JDKs | More test code |
| D-15 | `Idempotency-Key` is a required header (400 if missing). Former OQ-3 | Only client is the bundled UI, which always sends it; no user-visible effect | Non-UI clients must send a key |
| D-16 | Default port 8080, configurable via `notebook.port`; clear startup error if busy (R-10). Former OQ-4 | Conventional, low impact | Possible clash with other local servers |
| D-17 | Idempotency key rows are not cleaned up | No requirement; negligible size | Table grows slowly |

## 14. Risks and Trade-offs

| ID | Risk | Mitigation |
|---|---|---|
| R-01 | **Java 26 / Maven toolchain.** `mvn` is not on PATH; the IntelliJ-bundled Maven (3.9.16, starts on JDK 26.0.2) is the only known one. Default `maven-compiler-plugin`, `maven-surefire-plugin` and bytecode libraries may not support release 26 class files; not verified (no build was run). `source`/`target` produce a javac warning about the system modules path | Plan task 1 smoke test with pinned plugin versions (section 12). If it fails, escalate with evidence: newer plugin versions first, Java 25 LTS only with approval (A-002). Optionally `maven.compiler.release` as part of the approved pom set |
| R-02 | H2 2.x compatibility with JDK 26 is unverified; H2 not in local `~/.m2` (needs download) | Verify in plan task 1; pick and pin the version then; report if offline |
| R-03 | `com.sun.net.httpserver` is basic: prefix-matching contexts, no routing, no default read timeout | Exact-match routing in handlers, bounded thread pool, stream-level size cap, timeout properties or documented limit (section 7) |
| R-04 | **Updated (iteration 3):** hand-written parser risk removed by choosing Gson 2.15.0. New residual risk: Gson defaults are lenient (unknown fields ignored, duplicate keys last-wins, loose number mapping), so a naive `fromJson` would accept malformed requests. Rated Low after mitigation | `Json` adapter reads with strict `JsonReader` and checks structure itself, no reflective binding of requests; strictness unit tests (section 11); only `web/Json` depends on Gson |
| R-05 | If `HttpServer` proves infeasible (not expected), the fallback is Javalin (embedded Jetty) or Spring Boot, each requiring explicit approval; the `service`, `validation` and `persistence` layers are unaffected because only `web` would be replaced | Layering keeps the swap local |
| R-06 | File H2 database committed to Git by accident (no commit exists yet, `git add .` is the risk) | Anchored `.gitignore` as first plan task; verification checks `git status` shows no database files; Gate 3 diff review |
| R-07 | Assumptions A-001..A-009 were not individually confirmed; changes would affect schema limits and tests | Limits are constants in one place; validation and schema both derive from them |
| R-08 | Vague NFRs (REQ-019, REQ-020, REQ-023, REQ-024) rely on proposed proxies; no automated UI or cross-browser tests | Manual checklist recorded in verification; stated honestly as manual |
| R-09 | Stored XSS is the main residual risk if a future change introduces `innerHTML` | CSP, code review checklist item, API test with script payload |
| R-10 | Port 8080 may be in use | Configurable port; clear startup error |
| R-11 | H2 connection lifecycle defect (design review F-01) | Resolved by design in iteration 2 (section 8); guarded by repository and restart tests. Residual: Low |
| R-12 | Flaky concurrency tests | Latch-based barrier, no sleeps, bounded await (section 11). Residual: Low |
| R-13 | **Updated (iteration 3):** confirmed by smoke test, H2 counts UTF-16 units. A validator using `String.length()` would be wrong, and `VARCHAR(100)` would reject valid input. Residual: Low | Validator counts code points; columns `VARCHAR(200)`/`VARCHAR(4000)`; emoji boundary tests (100/2000 accepted, 101/2001 rejected) at validator, repository and API level (section 8) |

## 15. Requirement Traceability

| Requirement ID | Architecture Component |
|---|---|
| REQ-001 | UI form; `POST /api/notes`; NoteService; JdbcNoteRepository |
| REQ-002 | UI message area; list re-fetch after create; `201` response |
| REQ-003 | Idempotency design: client key, `idempotency_key` table, unique constraint, SQLState mapping, payload hash, replay after rollback (section 10, D-05); latch-based concurrency test |
| REQ-004 | `GET /api/notes`; JdbcNoteRepository; UI list; newest first (D-08) |
| REQ-005 | UI empty-list message when array is empty |
| REQ-006 | `GET /api/notes/{id}`; inline detail panel (D-10) |
| REQ-007 | UI re-fetch after every create/update/delete; detail panel re-fetched after update and closed after delete of the shown note; all reads from H2 |
| REQ-008 | UI edit mode pre-filled via `GET /api/notes/{id}`; `PUT` |
| REQ-009 | `PUT /api/notes/{id}`; NoteService; UI success message |
| REQ-010 | NotFoundException; ErrorMapper 404 (D-06) |
| REQ-011 | UI `window.confirm`; cancel sends no request (D-11) |
| REQ-012 | `DELETE /api/notes/{id}` `204`; UI message and re-fetch |
| REQ-013 | Same 404 path as REQ-010 (D-06) |
| REQ-014 | NoteValidator trim/blank checks; code-point limits; DB CHECK constraints and wider columns; emoji boundary tests |
| REQ-015 | `fields` map in 400 envelope; UI per-field messages |
| REQ-016 | Validate-before-persist in NoteService; single-statement UPDATE; transactional create |
| REQ-017 | UI keeps form values and idempotency key after 400; fresh key after 409 |
| REQ-018 | JdbcNoteRepository, Database (`DB_CLOSE_DELAY=-1`, `SHUTDOWN`, section 8), file H2 schema; restart test |
| REQ-019 | Single-page UI with all actions (D-10); manual check |
| REQ-020 | Local embedded H2, no pooling overhead; measured in verification |
| REQ-021 | RequestGuard, strict Gson adapter (`Json`), ErrorMapper, front-controller try/catch, exact-match routing, tests for bad input |
| REQ-022 | Layered packages and component split (sections 4, 5) |
| REQ-023 | Confirm dialog, validate-before-persist, Origin/content-type controls, CSP, DB constraints |
| REQ-024 | Vanilla HTML/CSS/JS only, standard `fetch`; manual check on Chrome, Edge, Firefox (A-009) |
| REQ-025 | Testing architecture (section 11), JUnit 5, fixed Clock, in-memory H2 with teardown, latch-based concurrency test |
| REQ-026 | Explicit 127.0.0.1 bind, Host check on all requests, no auth (residual risk stated), no external integrations, local run |
| REQ-027 | HTML/CSS/JS, Java, H2, Maven (section 3) |
| REQ-028 | No pom or `.gitignore` change by this document; approval set in section 12 |

## 16. Open Questions

No question remains open. OQ-1 (default H2 location) was decided by the user at Gate 2 as Option A. For the record:

- OQ-1: Default H2 location. **Option A (recommended by architect and design reviewer):** `./data/notebook` (resolved to an absolute path and logged at startup) with a `.gitignore` update adding anchored `/data/`, `*.mv.db`, `*.trace.db` (the edit needs approval). Option B: `~/.notebook/notebook`, which needs no `.gitignore` change and keeps data outside the repository (safer against accidental commits) but is harder to find and back up.

Resolved and no longer open: OQ-2 moved to the Gate 2 approval table (section 12); OQ-3 decided as D-15; OQ-4 decided as D-16; OQ-5 replaced by the plan task 1 toolchain smoke test with escalation only on failure (section 12); JSON codec decided as Gson 2.15.0 and versions approved at Gate 2b (iteration 3).

## 17. Revision History

| Iteration | Date | Change |
|---|---|---|
| 1 | 2026-11-25 | Initial architecture |
| 2 | 2026-11-25 | Responds to design review iteration 1. **F-01:** connection lifecycle rewritten (`DB_CLOSE_DELAY=-1` both modes, per-operation connections, `Database.close()`/`SHUTDOWN`, shutdown hook, test teardown, restart test closes before reopen; D-09, sections 5, 8, 11). **F-02:** idempotency specified (lock timeout vs `23505`, `payload_hash` definition, replay lookup after rollback, 409 UI behaviour, late retry after delete as accepted limitation, latch-based parallel test; sections 10, 11). **F-03:** OQ-2 moved to the Gate 2 table, OQ-3 and OQ-4 decided (D-15, D-16), OQ-5 replaced by plan task 1 smoke test, OQ-1 Option A recommended with anchored `/data/`, pinned versions and JSON codec choice added to the Gate 2 list (sections 12, 16). **Folded non-blocking items:** F-04 (Host check on all routes, `Origin: null`, media-type parsing, CSP `frame-ancestors`/`base-uri`/`form-action`, `no-store`), F-05 (code-point/emoji tests, `strip()`/`isBlank()` vs H2 `TRIM`), F-06 (anchored `.gitignore`, absolute DB path, reject `;` and `"`), F-07 (explicit IPv4 bind, residual-risk note), F-08 (JSON codec as Gate 2 choice, fuzz tests, R-04 Medium), F-09 (detail panel refresh), F-10 (exact-match routing, 404/405 edge cases, stream-level size cap, timeout note, exchange close), F-11 (key cleanup dropped, D-17; package folding left to planner), F-12 (pinned versions as a set, JUnit 5.x, fallback order), F-13 (last-write-wins noted for PR package). F-14 needs no architecture change. No application code, pom, `.gitignore` or requirement was changed. |
| 3 | 2026-11-25 | iteration 3: Gate 2b decisions (user-directed, not a design review verdict). JSON codec is Gson 2.15.0 behind a thin strict adapter instead of the hand-written codec (resolves F-08; D-04, R-04, sections 1, 3, 5, 11, 12). Approved versions: H2 2.5.252, Gson 2.15.0, JUnit Jupiter 5.14.4, maven-compiler-plugin 3.15.0, maven-surefire-plugin 3.5.4, `maven.compiler.release` 26. The smoke test proved H2 counts `VARCHAR` in UTF-16 units (F-05, R-13): columns are `title VARCHAR(200)` and `description VARCHAR(4000)` while validation counts Unicode code points (100 and 2000), never UTF-16 units; emoji boundary tests required (D-07, section 8). OQ-1 decided Option A (`./data/notebook`). Limitations L-1..L-6 recorded (section 18). No requirement was changed. |

## 18. Accepted Limitations (user-approved, Gate 2)

| ID | Limitation |
|---|---|
| L-1 | A late retry after a delete can recreate the note (the idempotency key outlives the note; section 10). |
| L-2 | Last write wins when two browser tabs edit the same note. |
| L-3 | Any local process can call the API and read the unencrypted H2 file. |
| L-4 | `localhost` may try `::1` first, causing a small delay (server binds IPv4 127.0.0.1). |
| L-5 | No automated UI tests; the UI is verified by the manual checklist. |
| L-6 | Idempotency keys are never cleaned up and id gaps are tolerated (D-17). |
