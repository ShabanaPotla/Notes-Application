---
run_id: "20261124-191246"
stage: implementation-planning
agent: implementation-planner
status: approved
inputs:
  - docs/runs/20261124-191246/01-requirements.md
  - docs/runs/20261124-191246/03-architecture.md
  - docs/runs/20261124-191246/04-design-review.md
  - docs/templates/05-plan.md
  - pom.xml
iteration: 2
created: "2026-11-25"
---

# Implementation Plan: Notes Application

Status: Gate 2 approved by the user; Gate 2b (exact versions) approved by the user. Iteration 2 of this plan applies the Gate 2b decisions (Gson adapter, exact versions, code-point validation with wider columns). TASK-001 and TASK-002 are already done (see `06-implementation.md`); TASK-003 onward may start in dependency order. This plan edit itself changes no application code, pom or `.gitignore`.

## 1. Overview

Preconditions checked: Gate 1 approved (state.json, A-001..A-009 used as written); architecture iteration 2 reviewed, design review iteration 2 "approved with conditions" with no blocking findings. Plan-level conditions from the review (section 11 of `04-design-review.md`) are all handled below.

Repository state (inspected): `pom.xml` has Java 26 source/target, no dependencies, no plugin versions. `src/main/java/org/example/Main.java` is IntelliJ boilerplate. No tests, no commits. Nothing reusable exists, so everything is new except the base package `org.example`.

Gate 2b decisions applied in this iteration: JSON codec is Gson 2.15.0 behind a strict adapter (TASK-003, 006, 011, 015); approved versions H2 2.5.252, Gson 2.15.0, JUnit Jupiter 5.14.4, maven-compiler-plugin 3.15.0, maven-surefire-plugin 3.5.4, `maven.compiler.release` 26; columns `title VARCHAR(200)`, `description VARCHAR(4000)` while validation counts code points 100/2000, never UTF-16 units (TASK-005, 007, 008, 015); H2 file `./data/notebook`; limitations L-1..L-6 (section 5). No dependency beyond this set may be added.

Approach: 21 small tasks. Two preparation tasks come first (1a `.gitignore`, 1b toolchain smoke test), then a bottom-up build (model, validation, JSON, database, repository, service, web, wiring), then tests that need the full stack, then the UI, then final checks. Tests are written in the same task as the code they cover; cross-cutting test tasks (API integration, concurrency, restart) are separate.

Conventions: base package `org.example`, new code under `org.example.notes.*` as in architecture section 4. Per design review F-11, the `validation` package may be folded into `service` without interface change. Task labels "1a" and "1b" from the design review map to TASK-001 and TASK-002.

Plan notes resolving review items F-15..F-18:

- F-15: Host-header failure and Origin failure both return `403` with error code `FORBIDDEN_ORIGIN` (same envelope as other errors). `403` is added to the API error list and to the API tests (TASK-011, TASK-015).
- F-16: In the concurrency test (TASK-016) a `503` is a test failure. The test runs against the real H2 default lock timeout. If flakes appear, the lock timeout is raised through the JDBC URL in test configuration only; the assertion is never weakened.
- F-17: `app.js` treats `200` (replay) and `201` identically: success message, list re-fetch, new idempotency key (TASK-019).
- F-18: `NotesServer.stop()` shuts down the executor and waits for it to drain up to the grace period (default 5 s) before returning; only then does the caller invoke `Database.close()` (TASK-012, TASK-014).
- F-14: no commit exists, so the boilerplate `Main.java` cannot be recovered from history. It is trivial; no action.

## 2. Implementation Sequence

1. Gate 2 approval of this plan (including the approvals listed in section 5).
2. TASK-001 (`.gitignore`) and TASK-002 (toolchain smoke test in a scratch directory outside the repository). Both precede all other work.
3. Gate 2b (approved): exact versions verified by TASK-002.
4. TASK-003 (apply approved pom set).
5. Core layers: TASK-004, 005, 006, 007, 008, 009, 010.
6. Web layer: TASK-011, 012, 013, 014.
7. Stack tests: TASK-015, 016, 017.
8. UI: TASK-018, 019.
9. Manual checks and wrap-up: TASK-020, 021.

## 3. Task Breakdown

Complexity: S small (under an hour of work), M medium, L large. Status: TASK-001 and TASK-002 done (evidence in `06-implementation.md`); all others pending, no longer blocked by a gate.

| Task ID | Title | Requirement IDs | Priority | Complexity | Dependencies | Blocked until |
|---|---|---|---|---|---|---|
| TASK-001 | (1a) `.gitignore` entries for H2 files | REQ-026, REQ-028 | P0 | S | None | Done |
| TASK-002 | (1b) Toolchain smoke test with pinned versions | REQ-025, REQ-027, REQ-028 | P0 | M | None (run after TASK-001) | Done |
| TASK-003 | Apply approved pom set | REQ-025, REQ-027, REQ-028 | P0 | S | TASK-002 | None (Gate 2b approved) |
| TASK-004 | Model records, exceptions, AppConfig | REQ-022, REQ-026 | P0 | S | TASK-003 | None (Gate 2b approved) |
| TASK-005 | NoteValidator and tests | REQ-014, REQ-015, REQ-016, REQ-025 | P0 | M | TASK-004 | None (Gate 2b approved) |
| TASK-006 | Gson-based strict `Json` adapter and strictness tests | REQ-021, REQ-025 | P0 | M | TASK-003 | None |
| TASK-007 | Database (URL, schema, close) | REQ-018 | P0 | M | TASK-004 | None (OQ-1 decided: Option A) |
| TASK-008 | NoteRepository and JdbcNoteRepository CRUD, tests | REQ-004, REQ-012, REQ-014, REQ-016, REQ-018, REQ-025 | P0 | M | TASK-007 | None (Gate 2b approved) |
| TASK-009 | Idempotent create (transaction, SQLState, replay) and tests | REQ-003, REQ-025 | P0 | L | TASK-008 | None (Gate 2b approved) |
| TASK-010 | NoteService, fake repository, tests | REQ-001, REQ-009, REQ-010, REQ-013, REQ-016, REQ-022, REQ-025 | P0 | M | TASK-005, TASK-008 | None (Gate 2b approved) |
| TASK-011 | RequestGuard, ErrorMapper, security headers | REQ-015, REQ-021, REQ-023, REQ-026 | P0 | M | TASK-004, TASK-006 | None (Gate 2b approved) |
| TASK-012 | NotesServer and StaticResourceHandler | REQ-021, REQ-026, REQ-027 | P1 | M | TASK-011 | None (Gate 2b approved) |
| TASK-013 | NotesApiHandler (routing, endpoints) | REQ-001..REQ-013, REQ-021, REQ-022 | P0 | L | TASK-006, TASK-009, TASK-010, TASK-011 | None (Gate 2b approved) |
| TASK-014 | Main wiring, shutdown hook, startup failure | REQ-021, REQ-026 | P1 | M | TASK-007, TASK-012, TASK-013 | None (Gate 2b approved) |
| TASK-015 | API integration tests | REQ-001..REQ-016, REQ-021, REQ-023, REQ-025, REQ-026 | P0 | L | TASK-014 | None (Gate 2b approved) |
| TASK-016 | Concurrency test (same idempotency key) | REQ-003, REQ-025 | P1 | M | TASK-015 | None (Gate 2b approved) |
| TASK-017 | Persistence-across-restart test | REQ-018, REQ-025 | P1 | S | TASK-014 | None (Gate 2b approved) |
| TASK-018 | UI: index.html and style.css | REQ-019, REQ-024, REQ-027 | P1 | M | TASK-013 | None (Gate 2b approved) |
| TASK-019 | UI: app.js behaviour | REQ-001..REQ-009, REQ-011, REQ-012, REQ-015, REQ-017, REQ-019, REQ-023 | P1 | L | TASK-018 | None (Gate 2b approved) |
| TASK-020 | Manual UI and performance checklist | REQ-002, REQ-005, REQ-007, REQ-011, REQ-019, REQ-020, REQ-024 | P2 | S | TASK-019, TASK-015 | None (Gate 2b approved) |
| TASK-021 | Run instructions, limitations record, final full test run | REQ-022, REQ-025, REQ-026 | P2 | S | All others | None (Gate 2b approved) |

Counts: 21 tasks. P0 = 13 (TASK-001..011, 013, 015), P1 = 6 (TASK-012, 014, 016, 017, 018, 019), P2 = 2 (TASK-020, 021), P3 = 0.

## 4. Task Details

### TASK-001 (1a): `.gitignore` entries for H2 files

- Description: Append anchored `/data/`, `*.mv.db`, `*.trace.db` to `.gitignore`. Do not remove or reorder existing entries. No `*.lock.db`.
- Files: `.gitignore`.
- Related requirements: REQ-026, REQ-028 (risk R-06, review F-06).
- Dependencies: none. Status: DONE (approved at Gate 2, evidence in `06-implementation.md`).
- Acceptance criteria: the three entries exist exactly once; `git check-ignore -v data/notebook.mv.db` and `git check-ignore -v x.trace.db` report a match; `git check-ignore src/main/resources/data/x` reports no match (anchoring works); `git status` shows only `.gitignore` changed by this task.
- Tests required: the `git check-ignore` commands above, output recorded in `06-implementation.md`.
- Complexity: S. Done (OQ-1 Option A chosen).

### TASK-002 (1b): Toolchain smoke test with pinned versions

- Description: In a scratch directory OUTSIDE the repository (so repo `pom.xml` stays untouched), create a throwaway Maven project using Java release 26, a candidate H2 2.x, JUnit 5.x (`junit-jupiter`), `maven-compiler-plugin` and `maven-surefire-plugin` with explicit versions, using the IntelliJ-bundled Maven 3.9.16 (`mvn` is not on PATH; the exact path is recorded in the evidence). The scratch project contains one trivial class, one placeholder JUnit 5 test, and one test that opens `jdbc:h2:mem:smoke;DB_CLOSE_DELAY=-1` on JDK 26, creates a table with the `TIMESTAMP(3) WITH TIME ZONE` and CHECK syntax from the architecture schema, inserts and reads a row, and runs `SHUTDOWN`. It also checks the JDK server timeout system property names for `com.sun.net.httpserver` (architecture section 7) and records which exist, and checks whether H2 `VARCHAR(100)` accepts 100 supplementary-plane characters (early signal for R-13; the real test is TASK-008).
- Files: scratch directory only (not committed). Evidence goes in `06-implementation.md`.
- Related requirements: REQ-025, REQ-027, REQ-028 (R-01, R-02, R-13).
- Dependencies: TASK-001 done first. Status: DONE (it downloaded artifacts to the local Maven cache; if offline, report it).
- Acceptance criteria: `mvn -v`, `mvn compile`, and `mvn test` each run with recorded command, exit code and output summary; all pass; final exact versions of H2, JUnit 5.x, surefire, compiler plugin are listed, with a statement whether `maven.compiler.release` was used and whether the javac "system modules path" warning appears. Result is written as a proposal for Gate 2b.
- Tests required: the smoke tests themselves; real executed output only.
- Complexity: M.
- Failure handling: if any step fails, the developer first retries once (transient failure rule), then tries newer plugin versions as the only automatic fallback. If still failing, STOP. No silent change to the Java release, no dependency swap, no pom edit. The orchestrator escalates to the user with the actual command output. Options offered to the user are: other plugin or library versions, or Java 25 LTS (which conflicts with approved A-002 and needs explicit approval). Nothing downstream starts until the user decides. Also stop if H2 on JDK 26 fails: report evidence, do not pick another database.

### TASK-003: Apply approved pom set

- Description: Edit `pom.xml` to add exactly the set approved at Gate 2b and nothing else: `com.h2database:h2` 2.5.252 (runtime scope), `com.google.code.gson:gson` 2.15.0 (compile scope), `org.junit.jupiter:junit-jupiter` 5.14.4 (test scope), `maven-compiler-plugin` 3.15.0, `maven-surefire-plugin` 3.5.4, and property `maven.compiler.release` = 26 replacing `maven.compiler.source`/`maven.compiler.target`. No exec plugin, no shade/jar plugin, no Mockito, no Jackson, no other version.
- Files: `pom.xml`.
- Related requirements: REQ-025, REQ-027, REQ-028.
- Dependencies: TASK-002 (done). Gate 2b approved. Not blocked.
- Acceptance criteria: the pom diff (pom.xml is untracked, so compare against the previous content recorded in the implementation notes) contains only the six approved items with exactly the versions above; `mvn test` runs with exit code 0 against the existing boilerplate; `mvn -v` and the command used are recorded.
- Tests required: `mvn test` (no tests yet; confirms build still works).
- Complexity: S. Blocked: no.

### TASK-004: Model records, exceptions, AppConfig

- Description: Create `Note` and `NoteInput` records, `NotFoundException`, `ConflictException`, and `AppConfig` (port default 8080 via `notebook.port`, DB path default `./data/notebook` via `notebook.db.path`, resolved to an absolute path, reject paths containing `;` or `"`, constants for limits 100/2000 (code points) in one place per R-07, with the column sizes 200/4000 documented next to them as derived values (twice the limit, because H2 counts UTF-16 units), request body cap 32 KB).
- Files: `org/example/notes/model/*`, `org/example/notes/config/AppConfig.java`, plus `AppConfigTest`.
- Related requirements: REQ-022, REQ-026 (A-001, D-16).
- Dependencies: TASK-003. Not blocked (default path `./data/notebook`, OQ-1 Option A).
- Acceptance criteria: defaults as stated; path with `;` or `"` throws a clear error; invalid port value is rejected; resolved path is absolute.
- Tests required: `AppConfigTest` for defaults, override, rejected path, invalid port.
- Complexity: S.

### TASK-005: NoteValidator and tests

- Description: Validator using `String.strip()` and `isBlank()`; both fields mandatory; limits 100 and 2000 counted in Unicode code points on the trimmed value (`codePointCount`, never `String.length()`, because H2 counts UTF-16 units and the smoke test proved it); returns a per-field message map; throws `ValidationException` carrying fields; returns trimmed `NoteInput`.
- Files: `org/example/notes/validation/NoteValidator.java`, `ValidationException.java`, `NoteValidatorTest`.
- Related requirements: REQ-014, REQ-015, REQ-016, REQ-025 (F-05).
- Dependencies: TASK-004.
- Acceptance criteria: empty, whitespace-only (including Unicode whitespace) and null/missing title or description each rejected with the field named; both-fields-invalid reports both; exactly 100/2000 accepted, 101/2001 rejected; emoji boundary: exactly 100 and 2000 supplementary-plane characters (200 and 4000 UTF-16 units) accepted, 101 and 2001 rejected with the field named; surrounding whitespace trimmed.
- Tests required: `NoteValidatorTest` covering the above (normal, invalid, missing fields).
- Complexity: M.

### TASK-006: Gson-based strict `Json` adapter and strictness tests

- Description: `Json` is a thin adapter over Gson 2.15.0; only this class (and its test) imports Gson. It must not rely on Gson defaults, which are lenient (unknown fields ignored, duplicate keys last-wins, numbers coerced to strings). Request parsing: read with `JsonReader` in strict mode (`Strictness.STRICT`), never `Gson.fromJson` into a class; the adapter checks the structure itself: exactly one top-level object; every value a JSON string; reject nested objects, arrays, numbers, booleans and null; reject duplicate keys (track seen names, do not let the last win); reject unknown fields (only `title` and `description`); report a missing `title` or `description` as a missing field (mapped to the validation error, REQ-015); after the object the reader must be at `END_DOCUMENT` (trailing data or garbage rejected); reject BOM, unpaired surrogates and `\u0000`; any `IOException`, `IllegalStateException`, `MalformedJsonException` or `NumberFormatException` is wrapped into one `MalformedRequestException` (mapped to 400 MALFORMED_REQUEST). Output: serialize `Note`, list of notes and the error envelope with Gson (explicit field order, ISO-8601 UTC timestamps as in architecture section 7).
- Files: `org/example/notes/web/Json.java`, `JsonTest`.
- Related requirements: REQ-021, REQ-025 (F-08 resolved by the Gson choice, R-04 updated).
- Dependencies: TASK-003 (Gson on the classpath).
- Acceptance criteria: valid `{"title":"a","description":"b"}` parses; each of the following is rejected with `MalformedRequestException` (test per case): nested object value, array value, number value, boolean, null value, duplicate `title` key (with different values, proves not last-wins), unknown extra field, missing `title`, missing `description`, trailing data (`{...} {...}` and `{...}x`), empty body, top-level array or string, BOM prefix, unpaired surrogate escape, `\u0000`, bad escape, unterminated string, unterminated object; a large string (up to the 32 KB cap) and deeply nested input (for example 10000 opening brackets) are handled without stack overflow or hang; output escaping round-trips quotes, backslashes, control characters, `<script>` text and emoji.
- Tests required: `JsonTest` with every case above (strictness tests are the closing evidence for F-08).
- Complexity: M.

### TASK-007: Database (URL, schema, close)

- Description: `Database` builds the URL `jdbc:h2:file:<absolute-path>;DB_CLOSE_DELAY=-1` (file) or `jdbc:h2:mem:<name>;DB_CLOSE_DELAY=-1` (tests), opens a new connection per call, creates the two tables with `IF NOT EXISTS` at startup (schema from architecture section 8: `title VARCHAR(200)`, `description VARCHAR(4000)`; the validator, not the column, enforces the 100/2000 code-point limits), and provides an idempotent `close()` that runs `SHUTDOWN`.
- Files: `org/example/notes/persistence/Database.java`, `DatabaseTest`.
- Related requirements: REQ-018 (F-01, D-09).
- Dependencies: TASK-004. Not blocked.
- Acceptance criteria: schema created on an empty database; calling startup twice is harmless; data written on one connection is visible on a later connection after the first closed (in-memory); `close()` can be called twice; file database writes to the configured path and nothing under the repository other than the ignored `data/` directory (tests use a temp directory).
- Tests required: `DatabaseTest` with `@AfterEach` close.
- Complexity: M.

### TASK-008: NoteRepository and JdbcNoteRepository CRUD

- Description: `NoteRepository` interface and `JdbcNoteRepository` with `PreparedStatement` only: findAll (`ORDER BY created_at DESC, id DESC`), findById, update (row-count 0 means not found), delete (row-count 0 means not found), plain create. Timestamps from an injected `Clock`.
- Files: `org/example/notes/persistence/NoteRepository.java`, `JdbcNoteRepository.java`, `JdbcNoteRepositoryTest`.
- Related requirements: REQ-004, REQ-012, REQ-014, REQ-016, REQ-018, REQ-025 (F-01, F-05).
- Dependencies: TASK-007.
- Acceptance criteria: CRUD works against in-memory H2; newest first with fixed Clock; update/delete of unknown id reports not found and changes nothing; SQL special characters (`'`, `;`, `--`) stored literally; emoji boundary against the real columns: a title of exactly 100 and a description of exactly 2000 supplementary-plane characters (200 and 4000 UTF-16 units) round-trip unchanged in `VARCHAR(200)`/`VARCHAR(4000)`, and a direct insert beyond the column size fails as expected (the validator remains the authoritative limit); data survives many operations (guards F-01).
- Tests required: `JdbcNoteRepositoryTest` (normal, not found, boundary, special characters, survives across operations).
- Complexity: M.

### TASK-009: Idempotent create

- Description: Implement transactional create with `Idempotency-Key`: insert note and key in one transaction (`autoCommit=false`); SQLState `23505` leads to rollback, fresh connection and replay lookup; compare `payload_hash` (SHA-256 over `len ":" title len ":" description`, trimmed values, UTF-8 byte lengths, lowercase hex); same hash returns the stored note flagged as replay (`200`), different hash throws `ConflictException`; lock timeout (SQLState `50200`) rolls back, retries the whole create once, then throws a busy exception mapped to `503`; missing row at replay time retries create once; any other SQLException rolls back and propagates.
- Files: `JdbcNoteRepository.java` (create method), a small hash helper in `persistence`, `JdbcNoteRepositoryIdempotencyTest`.
- Related requirements: REQ-003, REQ-025 (F-02, D-05).
- Dependencies: TASK-008.
- Acceptance criteria: first create stores one note and one key row; same key and payload returns the same note id and no second row; same key with different payload throws conflict and stores nothing new; hash differs for `("a\nb","c")` and `("a","b\nc")`; a failed create leaves no orphan note row; id gaps are tolerated (test does not assert contiguous ids).
- Tests required: repository tests for each bullet. Lock-timeout mapping tested at unit level through a repository seam or a deliberately held lock on a second connection, deterministic and bounded.
- Complexity: L.

### TASK-010: NoteService, fake repository, tests

- Description: `NoteService` validates first, then calls the repository; throws `NotFoundException` for update/delete of unknown id; returns replay flag from create. Hand-written in-memory fake repository in test sources.
- Files: `org/example/notes/service/NoteService.java`, test `NoteServiceTest`, `FakeNoteRepository` (test).
- Related requirements: REQ-001, REQ-009, REQ-010, REQ-013, REQ-016, REQ-022, REQ-025.
- Dependencies: TASK-005, TASK-008 (interface).
- Acceptance criteria: invalid create or update records zero repository calls; invalid update leaves the stored note equal to its prior value; update and delete of unknown id throw `NotFoundException` with identical behaviour; valid operations pass trimmed values.
- Tests required: `NoteServiceTest` (normal, invalid, missing field, not found, no call on invalid).
- Complexity: M.

### TASK-011: RequestGuard, ErrorMapper, security headers

- Description: (`Json` strictness failures arrive as `MalformedRequestException` and map to 400.) `RequestGuard` for every request on both contexts: exact Host check (`localhost` or `127.0.0.1` plus the configured or bound port), Origin check on POST/PUT/DELETE (absent passes; `null` or any other value rejected), media-type check by parsed media type, `Idempotency-Key` format `[A-Za-z0-9-]{1,64}` check, bounded stream read at 32 KB, method check. Host and Origin failures return `403` (F-15). `ErrorMapper` produces the single error envelope and maps validation 400, not found 404, conflict 409, busy 503, 413, 415, 405, unexpected 500 with a generic message. A helper adds `Cache-Control: no-store` on API responses and the CSP, `nosniff` headers.
- Files: `org/example/notes/web/RequestGuard.java`, `ErrorMapper.java`, `SecurityHeaders.java` (name at developer discretion), unit tests `RequestGuardTest`, `ErrorMapperTest`.
- Related requirements: REQ-015, REQ-021, REQ-023, REQ-026 (F-04, F-15).
- Dependencies: TASK-004, TASK-006.
- Acceptance criteria: unit tests cover Host match and mismatch, port mismatch, `Origin: null`, foreign Origin, absent Origin, `application/json; charset=utf-8` accepted, `text/plain` and form types rejected, oversized body with and without `Content-Length` yields 413, mapper status per exception, 500 message contains no stack trace or note content. The exact CSP string equals architecture section 9.
- Tests required: as listed (normal, invalid input, error handling).
- Complexity: M.

### TASK-012: NotesServer and StaticResourceHandler

- Description: `NotesServer` binds `InetAddress.getByAddress(new byte[]{127,0,0,1})`, fixed small thread pool, two contexts (`/api/notes`, `/`) that perform exact-match routing in the handler; port 0 supported for tests with allowed Host computed after bind; `stop()` stops accepting, shuts down the executor and waits for drain up to the grace period (F-18). `StaticResourceHandler` serves only `/`, `/index.html`, `/app.js`, `/style.css` from classpath resources, GET only, correct content types, security headers; everything else 404, other methods 405 with `Allow`.
- Files: `org/example/notes/web/NotesServer.java`, `StaticResourceHandler.java`, `src/main/resources/static/` placeholder files for tests if the UI is not yet written (replaced in TASK-018).
- Related requirements: REQ-021, REQ-026, REQ-027.
- Dependencies: TASK-011.
- Acceptance criteria: server starts on port 0 and reports the bound port; unknown static path (`/secret`, `/../pom.xml`, `/static/app.js`) returns 404; `POST /` returns 405; Host mismatch returns 403 on a static path; `stop()` returns after in-flight requests finish or the grace period ends.
- Tests required: covered by TASK-015 plus a small `StaticResourceHandlerTest` for whitelist behaviour.
- Complexity: M.

### TASK-013: NotesApiHandler

- Description: Exact-match routing for `/api/notes` and `/api/notes/{digits}`; everything else under `/api/` returns 404 (`/api/notesfoo`, `/api/notes/`, `/api/notes/1/x`, non-numeric or out-of-range id); unsupported methods including `HEAD` and `OPTIONS` return 405 with `Allow`; endpoints per architecture section 7; `Location` header on 201; replay returns 200; front-controller try/catch that always closes the exchange in `finally`.
- Files: `org/example/notes/web/NotesApiHandler.java`.
- Related requirements: REQ-001..REQ-013, REQ-021, REQ-022 (F-10).
- Dependencies: TASK-006, TASK-009, TASK-010, TASK-011.
- Acceptance criteria: status codes and bodies match the architecture table; missing `Idempotency-Key` returns 400 MISSING_IDEMPOTENCY_KEY; an unexpected exception produces 500 with the generic message and the server keeps serving. Verified through TASK-015.
- Tests required: through TASK-015 (the handler is exercised over real HTTP).
- Complexity: L.

### TASK-014: Main wiring, shutdown hook, startup failure

- Description: Replace boilerplate `org.example.Main`: read `AppConfig`, set the JDK server timeout system properties (names confirmed in TASK-002; if none exist, document the accepted localhost-only limit), log the resolved absolute DB path, create `Database`, repository, service, handler, server, register a JVM shutdown hook that calls `NotesServer.stop()` first and `Database.close()` second (F-18), start. Startup failures (port in use, DB locked or unwritable, rejected path) log without secrets and exit non-zero.
- Files: `src/main/java/org/example/Main.java`.
- Related requirements: REQ-021, REQ-026.
- Dependencies: TASK-007, TASK-012, TASK-013.
- Acceptance criteria: running `Main` starts the server on 127.0.0.1:8080 and `GET /` returns the page; starting a second instance exits non-zero with a clear message; stopping the process closes the database cleanly (manual check recorded); no credentials or note content in logs.
- Tests required: a startup test that `Main`'s wiring, or an extracted factory, starts and stops on port 0 with an in-memory database; port-in-use test using an ephemeral occupied port.
- Complexity: M.

### TASK-015: API integration tests

- Description: Real `NotesServer` on port 0, in-memory H2, `java.net.http.HttpClient`, fixed Clock. Teardown stops the server then closes the database.
- Files: `src/test/java/org/example/notes/web/NotesApiIntegrationTest.java` (may be split).
- Related requirements: REQ-001..REQ-016, REQ-021, REQ-023, REQ-025, REQ-026 (F-04, F-10, F-15).
- Dependencies: TASK-014.
- Acceptance criteria (each is a test): create/list/get/update/delete happy paths and status codes; empty list returns `[]`; newest first; validation 400 with `fields` for each of empty, whitespace-only, missing, over-limit on create and on update, stored data unchanged after failed update; PUT and DELETE of unknown id both return identical 404 body; non-numeric id 404; routing edge cases `/api/notesfoo`, `/api/notes/`, `/api/notes/1/x` return 404; `HEAD`/`OPTIONS` return 405 with `Allow`; `415` for wrong media type while `application/json; charset=utf-8` passes; `413` for oversized body with `Content-Length` and with chunked body; malformed JSON 400; missing Idempotency-Key 400; same key and payload sequential replay returns 200 and same id; same key different payload 409; Host rejection (403) on an API path and a static path; `Origin: null` and foreign Origin rejected with 403 on writes; no Origin accepted; server still answers after each bad request; `<script>` text round-trips unmodified; response headers include CSP with `frame-ancestors`, `nosniff`, and `no-store` on API responses; 100/2000 emoji create succeeds through the API, and 101/2001 emoji are rejected with 400 and the field named; unknown field, duplicate key, numeric value and trailing data in the request body each return 400 MALFORMED_REQUEST (proves the Gson adapter is strict end to end).
- Tests required: this task is the tests.
- Complexity: L.

### TASK-016: Concurrency test

- Description: N (for example 8) threads POST the same key and payload released together by a `CountDownLatch`; bounded `await`; no sleeps. Variant: same key, different payloads.
- Files: `src/test/java/org/example/notes/web/IdempotencyConcurrencyTest.java`.
- Related requirements: REQ-003, REQ-025 (F-02, F-16).
- Dependencies: TASK-015.
- Acceptance criteria: every response is 201 or 200; exactly one 201; all responses carry the same note id; exactly one row in `note` and one in `idempotency_key`; variant: one 201, the rest 409 or 200, one row. A `503` or a timeout fails the test. Test passes in at least 10 consecutive runs (loop run recorded in verification), using the H2 default lock timeout.
- Tests required: this task is the test.
- Complexity: M.

### TASK-017: Persistence-across-restart test

- Description: Temp-directory file database: start server A, create a note, stop A, `Database.close()` on A, start server B on the same file, list, assert the note is present, stop and close B.
- Files: `src/test/java/org/example/notes/PersistenceRestartTest.java`.
- Related requirements: REQ-018, REQ-025 (F-01).
- Dependencies: TASK-014.
- Acceptance criteria: note created before restart is returned after restart with identical fields and ids; temp files cleaned up; no files created in the repository tree.
- Tests required: this task is the test.
- Complexity: S.

### TASK-018: UI index.html and style.css

- Description: Single page: header, message area, create/edit form (title input, description textarea, per-field message elements), notes list with empty-list message, inline detail panel, buttons Edit and Delete, Create button. No inline scripts or handlers, no `innerHTML`; `white-space: pre-wrap` for description; basic responsive layout for desktop browsers.
- Files: `src/main/resources/static/index.html`, `style.css`.
- Related requirements: REQ-019, REQ-024, REQ-027.
- Dependencies: TASK-013.
- Acceptance criteria: page loads under the CSP without console errors; all actions have a visible control; markup validates by inspection.
- Tests required: covered by TASK-020 and the static handler test. Complexity: M.

### TASK-019: UI app.js behaviour

- Description: `fetch` against the API; list render using `textContent`; detail panel; create and edit via one form; success and error messages composed in the UI; per-field validation messages from `error.fields`; form values kept after 400 and after network or 5xx failure; `window.confirm` before delete, no request on cancel; idempotency key as UUID created when the create form opens and after success, reused for retries and double-clicks, kept after 400, replaced after 409 with the documented message; submit disabled while in flight; `200` and `201` treated identically (F-17); after update, re-fetch list and, if the detail panel shows that note, re-fetch it; after delete of the shown note, close the panel; 404 on update or delete shows "Note not found." and re-fetches the list.
- Files: `src/main/resources/static/app.js`.
- Related requirements: REQ-001..REQ-009, REQ-011, REQ-012, REQ-015, REQ-017, REQ-019, REQ-023.
- Dependencies: TASK-018.
- Acceptance criteria: every item in the description verified in TASK-020; code contains no `innerHTML`, `eval`, or inline handler (checked by a grep recorded in the implementation notes).
- Tests required: manual (no JS test framework per architecture section 11); API behaviour already covered by TASK-015. Complexity: L.

### TASK-020: Manual UI and performance checklist

- Description: Execute the manual checklist from architecture section 11 in Chrome, Edge and Firefox (A-009) and record real results: confirm dialog cancel and accept, double-click create produces one note, empty-list message, field messages, form kept after failure, XSS payload displays as text, edit the note shown in the detail panel, delete the note shown in the detail panel, resubmit after a 409, restart persistence, each operation under 2 s with the local dataset. If a browser is unavailable, record it as a skipped check, never as passed.
- Files: results go to `06-implementation.md` / verification evidence (no new source files).
- Related requirements: REQ-002, REQ-005, REQ-007, REQ-011, REQ-019, REQ-020, REQ-024.
- Dependencies: TASK-019, TASK-015.
- Acceptance criteria: checklist complete with actual outcome per browser and per item. Complexity: S.

### TASK-021: Run instructions, limitations record, final full test run

- Description: Record in `06-implementation.md` (and a README run section if the user approves editing README): how to run (IntelliJ Maven path, `Main`, URL), the accepted limitations for the PR package (late retry after delete recreates the note, last-write-wins in two tabs, any local process can use the API, unencrypted H2 file, `::1` fallback delay), and the final `mvn test` run. Check `git status` shows no `*.mv.db`, `*.trace.db` or `data/` content, and no `.env` or `.mcp.json`.
- Files: `docs/runs/20261124-191246/06-implementation.md` (written by the developer), optional README section.
- Related requirements: REQ-022, REQ-025, REQ-026.
- Dependencies: all other tasks.
- Acceptance criteria: `mvn test` command, exit code, counts of tests run, failed, skipped recorded from the real run; `git status` check recorded; limitations listed. Complexity: S.

## 5. Gate 2 Approvals (recorded) and Accepted Limitations

Gate 2 and Gate 2b are approved by the user (decisions recorded in `06-implementation.md`, "Gate 2 decisions"). The previously open items are decided as follows.

| # | Item | Decision |
|---|---|---|
| G2-1 | OQ-1: H2 file location | Option A: `./data/notebook`, resolved to an absolute path and logged |
| G2-2 | `.gitignore` edit (TASK-001) | Approved and done: `/data/`, `*.mv.db`, `*.trace.db` |
| G2-3 | Pom and dependency set (TASK-003) | Approved at Gate 2b, exact versions: H2 2.5.252 (runtime), Gson 2.15.0, JUnit Jupiter 5.14.4 (test), maven-compiler-plugin 3.15.0, maven-surefire-plugin 3.5.4, `maven.compiler.release` 26. Java release stays 26 (A-002). Nothing else may be added without a new approval |
| G2-3b | Gate 2b | Approved. Smoke test (TASK-002) passed with the DB column finding below |
| G2-4 | JSON codec | Gson 2.15.0 behind a strict adapter (replaces the hand-written codec) |
| G2-5 | Project structure change | Approved: replace boilerplate `org.example.Main`, add `org.example.notes.*`, `src/main/resources/static`, `src/test/java` |
| G2-6 | Accepted limitations | L-1..L-6 below |
| G2-7 | TASK-002 | Done, in a disposable directory outside the project |
| G2b-1 | Column sizes and validation | `title VARCHAR(200)`, `description VARCHAR(4000)`; validation counts Unicode code points (100 and 2000), never UTF-16 units (H2 counts UTF-16 units, proved by the smoke test); emoji boundary tests required |

Accepted limitations (recorded again in the PR package):

- L-1 A late retry after a delete can recreate the note.
- L-2 Last write wins when two browser tabs edit the same note.
- L-3 Any local process can call the API and read the unencrypted H2 file.
- L-4 `localhost` may try `::1` first, causing a small delay (server binds IPv4 127.0.0.1).
- L-5 No automated UI tests; UI verified by manual checklist.
- L-6 Idempotency keys are never cleaned up and id gaps are tolerated.

## 6. Dependency Order

```
TASK-001 -> TASK-002 -> [Gate 2b] -> TASK-003 -> TASK-004 -> TASK-005 --------------\
                                          |          |                               \
                                          |          +-> TASK-007 -> TASK-008 -> TASK-009
                                          |                                \           \
                                          +-> TASK-006                      +-> TASK-010 \
                                          |       \                              |       \
                                          |        +-> TASK-011 -> TASK-012       |        |
                                          |                  \                     v        v
                                          |                   +----------------> TASK-013 (needs 006, 009, 010, 011)
                                          |                                         |
                                          +-------- TASK-007 + 012 + 013 --------> TASK-014
                                                                                      |
                                                  TASK-015 <--------------------------+--> TASK-017
                                                     |
                                                  TASK-016        TASK-013 -> TASK-018 -> TASK-019 -> TASK-020 -> TASK-021
```

Parallelisable after TASK-004: TASK-005, 006, 007 (independent). TASK-011 can run alongside TASK-008..010. TASK-018 can start once the API shape in TASK-013 is stable.

## 7. Blocked Tasks

Gate 2 and Gate 2b are approved, so no task is blocked by a gate. TASK-001 and TASK-002 are done.

| Task | Blocked by | Unblocked when |
|---|---|---|
| TASK-003 | Nothing (TASK-002 done, Gate 2b approved) | Ready |
| TASK-004..TASK-021 | Their dependencies in section 3 only | Preceding tasks done |
| Any unplanned dependency or pom change | New user approval | User approves; never added silently |
| Gate 3 (push and PR) | Explicit user authorization | After verification and PR package |

## 8. Testing Plan (REQ-025)

All tests are JUnit 5, deterministic (fixed `Clock`, unique in-memory database names, port 0, no sleeps, bounded waits), no Mockito, no network beyond localhost, every test that owns a `Database` or `NotesServer` closes it in teardown. Run with the approved Maven: `mvn test`; results recorded from real runs only.

| Test class | Level | Task | Covers | REQ |
|---|---|---|---|---|
| `AppConfigTest` | Unit | 004 | defaults, rejected path, invalid port | REQ-026, REQ-021 |
| `NoteValidatorTest` | Unit | 005 | valid, empty, whitespace, missing, limits 100/2000 and 101/2001, emoji code points | REQ-014, 015, 016, 025 |
| `JsonTest` | Unit (strictness) | 006 | Gson adapter: nesting, non-string values, duplicate keys, unknown and missing fields, trailing data, escaping, bounded inputs | REQ-021, 025 |
| `DatabaseTest` | Repository | 007 | schema, close idempotent, data visible across connections | REQ-018 |
| `JdbcNoteRepositoryTest` | Repository | 008 | CRUD, order, not found, special characters, 100/2000 emoji | REQ-004, 012, 014, 016, 018 |
| `JdbcNoteRepositoryIdempotencyTest` | Repository | 009 | replay, conflict, hash prefix, rollback, lock timeout | REQ-003 |
| `NoteServiceTest` | Unit with fake | 010 | validate-before-persist, not found, unchanged on invalid update | REQ-001, 009, 010, 013, 016 |
| `RequestGuardTest`, `ErrorMapperTest` | Unit | 011 | Host, Origin, media type, size, status mapping | REQ-015, 021, 023, 026 |
| `StaticResourceHandlerTest` | Integration | 012 | whitelist, 404, 405 | REQ-021, 027 |
| Startup test | Integration | 014 | start/stop wiring, port in use | REQ-021, 026 |
| `NotesApiIntegrationTest` | API integration | 015 | all endpoints and statuses, routing, 405, 413, 415, 403, headers, XSS round trip, emoji | REQ-001..016, 021, 023, 026 |
| `IdempotencyConcurrencyTest` | Concurrency | 016 | latch barrier, one 201, one row, 503 is failure | REQ-003 |
| `PersistenceRestartTest` | Integration | 017 | create, close, reopen, list | REQ-018 |
| Manual checklist | Manual | 020 | UI behaviour, browsers, 2 s timing | REQ-002, 005, 007, 011, 019, 020, 024 |

Required acceptance coverage from the design review: F-01 (TASK-007, 008, 017), F-02 (TASK-009, 016), F-04 (TASK-011, 015), F-05 (TASK-005, 008, 015), F-08 (TASK-006), F-10 (TASK-013, 015), F-15 (TASK-011, 015), F-16 (TASK-016), F-17 (TASK-019, 020), F-18 (TASK-012, 014).

Not tested automatically (stated honestly): browser UI behaviour and cross-browser compatibility (manual, TASK-020); the 2-second performance target is a manual timing on the local dataset.

## 9. Risks

| ID | Risk | Mitigation in this plan |
|---|---|---|
| R-01, R-02, R-14 | Release 26 not supported by default plugins; H2 on JDK 26 unverified; offline artifact download | TASK-002 first; scratch dir; escalate with evidence on failure; no silent change |
| R-04 | Gson leniency (unknown fields, duplicate keys last-wins, loose numbers) | TASK-006 strict adapter with `JsonReader`, structure checks and strictness tests; TASK-015 end-to-end 400 cases |
| R-06, R-13 (review) | Personal notes committed by accident | TASK-001 first; TASK-021 `git status` check; Gate 3 diff review |
| R-11 | Connection lifecycle defect | TASK-007, 008, 017 |
| R-12 | Flaky concurrency test | TASK-016 latch design; 10 consecutive runs; no assertion weakening |
| R-13 (architecture) | H2 VARCHAR counts UTF-16 units (confirmed) | Code-point validation (TASK-005), columns 200/4000 (TASK-007), emoji boundary tests (TASK-005, 008, 015) |
| R-03 | JDK HttpServer limits (routing, timeouts) | TASK-011, 013, 014; limit documented if timeout property missing |
| R-05 | HttpServer proves infeasible | Report; Javalin or Spring Boot would need approval; lower layers unaffected |
| R-07 | Assumptions A-001..A-009 change | Limits kept in one constants location (TASK-004) |
| R-08 | Vague NFRs, no UI automation | Manual checklist TASK-020, recorded honestly |
| R-09 | Stored XSS if `innerHTML` introduced | CSP, grep check in TASK-019, API round-trip test |
| R-10 | Port 8080 busy | Configurable port, clear startup error (TASK-014) |
| Plan-specific | A pom change after Gate 2b is needed for an unforeseen dependency | Stop and request a new approval; never add silently |

## 10. Requirement-to-Task Traceability

| Requirement ID | Task IDs |
|---|---|
| REQ-001 | TASK-010, TASK-013, TASK-015, TASK-019 |
| REQ-002 | TASK-013, TASK-015, TASK-019, TASK-020 |
| REQ-003 | TASK-009, TASK-013, TASK-015, TASK-016, TASK-019 |
| REQ-004 | TASK-008, TASK-013, TASK-015, TASK-019 |
| REQ-005 | TASK-015, TASK-019, TASK-020 |
| REQ-006 | TASK-013, TASK-015, TASK-019 |
| REQ-007 | TASK-019, TASK-020 |
| REQ-008 | TASK-013, TASK-015, TASK-019 |
| REQ-009 | TASK-010, TASK-013, TASK-015, TASK-019 |
| REQ-010 | TASK-010, TASK-013, TASK-015 |
| REQ-011 | TASK-019, TASK-020 |
| REQ-012 | TASK-008, TASK-013, TASK-015, TASK-019 |
| REQ-013 | TASK-010, TASK-013, TASK-015 |
| REQ-014 | TASK-005, TASK-008, TASK-010, TASK-015 |
| REQ-015 | TASK-005, TASK-011, TASK-015, TASK-019 |
| REQ-016 | TASK-005, TASK-008, TASK-010, TASK-015 |
| REQ-017 | TASK-019, TASK-020 |
| REQ-018 | TASK-007, TASK-008, TASK-017 |
| REQ-019 | TASK-018, TASK-019, TASK-020 |
| REQ-020 | TASK-020 |
| REQ-021 | TASK-006, TASK-011, TASK-012, TASK-013, TASK-014, TASK-015 |
| REQ-022 | TASK-004, TASK-010, TASK-013, TASK-021 |
| REQ-023 | TASK-011, TASK-015, TASK-019 |
| REQ-024 | TASK-018, TASK-020 |
| REQ-025 | TASK-002, TASK-003, TASK-005, TASK-006, TASK-008, TASK-009, TASK-010, TASK-015, TASK-016, TASK-017, TASK-021 |
| REQ-026 | TASK-001, TASK-004, TASK-011, TASK-012, TASK-014, TASK-021 |
| REQ-027 | TASK-002, TASK-003, TASK-012, TASK-018 |
| REQ-028 | TASK-001, TASK-002, TASK-003 |

All 28 requirements have at least one task. No task exists without a requirement.

## 11. Human Approval

- Status: approved
- Gate 2 user approval: APPROVED
- Gate 2b (exact versions): APPROVED
- Approved by: the user (2026-11-25), recorded in `06-implementation.md`
- Decisions applied in iteration 2 of this plan: Gson adapter, exact versions, column sizes with code-point validation, OQ-1 Option A, limitations L-1..L-6.
- Next agent: developer (TASK-003 onward). Gate 3 (GitHub push and PR) remains pending and is not given.
