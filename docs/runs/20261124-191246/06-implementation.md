---
run_id: "20261124-191246"
stage: implementation
status: implemented_pending_manual_checks
note: TASK-001 to TASK-019 done, TASK-021 mostly done, TASK-020 pending manual execution by the user. See the second part of this file.
---

# Implementation Log

## Gate 2 decisions (user, 2026-11-25)

1. H2 file storage at `./data/notebook` (OQ-1 Option A).
2. `.gitignore` entries `/data/`, `*.mv.db`, `*.trace.db`.
3. H2 2.x, JUnit 5.x, pinned Maven compiler and Surefire plugins; exact versions subject to Gate 2b.
4. JSON codec: **Gson** (replaces the hand-written default; TASK-006 becomes a thin adapter with the same strictness tests; Gson is added to the pom at TASK-003).
5. Project structure approved (replace `Main.java`, `org.example.notes.*`, `src/main/resources/static`, `src/test/java`).
6. Accepted limitations (small, local, single-user application):
   - L-1 A late retry after a delete can recreate the note (idempotency key outlives the note).
   - L-2 Last write wins when two browser tabs edit the same note.
   - L-3 Any local process can call the API and read the unencrypted H2 file.
   - L-4 `localhost` may try `::1` first, causing a small delay (server binds IPv4 127.0.0.1).
   - L-5 No automated UI tests; UI verified by manual checklist.
   - L-6 Idempotency keys are never cleaned up and id gaps are tolerated.
7. TASK-002 approved with restrictions: disposable directory outside the project, minimum Maven/Java 26 compatibility check only, no other experiments.

Approval of Gate 2 for TASK-003 onward is NOT given yet; it waits for Gate 2b.

## TASK-001: `.gitignore` entries — DONE

Appended the three entries under a comment; no existing entry changed.

| Check | Result |
|---|---|
| `git check-ignore -v data/notebook.mv.db` | matched `.gitignore:53:/data/` |
| `git check-ignore -v x.trace.db` | matched `.gitignore:55:*.trace.db` |
| `git check-ignore -v src/main/resources/data/x` | no match, exit 1 (anchoring works) |

`.gitignore` is still untracked (no commits exist), so `git status` cannot show it as a modification. Nothing staged or committed.

## TASK-002: Toolchain smoke test — DONE, with one finding

Location: `%TEMP%\notebook-smoke-20261125` (outside the repo, disposable). Repo `pom.xml` and `src/` untouched. Maven: IntelliJ bundled `...\maven3\bin\mvn.cmd`. Artifacts downloaded from Maven Central into `~/.m2`.

| Command | Exit | Result |
|---|---|---|
| `mvn -v` | 0 | Maven 3.9.16, Java 26.0.2 (Oracle), Windows 11 |
| `mvn -B -q compile` (`maven.compiler.release=26`) | 0 | compiled, no output |
| `mvn -B test` (run 1) | 1 | 1 test, 1 error: `Value too long for column "TITLE CHARACTER VARYING(100)"` on insert of 100 emoji (H2 reported length 200) |
| `mvn -B test` (run 2, column widened to `VARCHAR(200)` in the scratch test only) | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS |

Findings:
- Maven compiler 3.15.0 and Surefire 3.5.4 work with `release` 26 on JDK 26.0.2; JUnit 5 provider auto-detected.
- H2 2.5.252 opens an in-memory database with `DB_CLOSE_DELAY=-1`, accepts `TIMESTAMP(3) WITH TIME ZONE`, a CHECK with `TRIM`, identity key, prepared insert/select and `SHUTDOWN` on JDK 26.
- Gson 2.15.0 parsed a JSON object on JDK 26.
- **R-13 confirmed:** H2 `VARCHAR(n)` counts UTF-16 code units, so 100 supplementary characters (emoji) do not fit in `VARCHAR(100)`. The run-1 failure is deterministic, not transient, so it was not retried unchanged. Run 2 checked the rest of the stack with a wider column. Per architecture: validate in code points (A-001: 100 / 2000) and size columns to at least twice the limit (`VARCHAR(200)` / `VARCHAR(4000)`), with the TASK-008 emoji boundary test. Needs Gate 2b acknowledgement.
- No javac "system modules path" warning appeared (`release` used).
- Not done, by instruction: JDK HttpServer timeout property check and any other experiment. Deferred to the developer task that needs it.

## Proposed exact versions for Gate 2b

| Item | Version |
|---|---|
| `com.h2database:h2` | 2.5.252 |
| `com.google.code.gson:gson` | 2.15.0 |
| `org.junit.jupiter:junit-jupiter` (test) | 5.14.4 |
| `maven-compiler-plugin` | 3.15.0 |
| `maven-surefire-plugin` | 3.5.4 |
| `maven.compiler.release` | 26 (replaces `maven.compiler.source`/`target`) |

---

# Implementation of TASK-003 to TASK-021 (developer, 2026-11-25)

Gate 2 and Gate 2b are approved (per the orchestrator instruction). Maven: `C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.0.1\plugins\maven-plugin\lib\maven3\bin\mvn.cmd` (Maven 3.9.16, JDK 26.0.2). Nothing was staged, committed or pushed. No CHANGELOG or PR package was created.

## Task status

| Task | Status | Notes |
|---|---|---|
| TASK-003 | DONE | pom set applied, see below |
| TASK-004 | DONE | `Note`, `NoteInput`, `CreateResult`, `NotFoundException`, `ConflictException`, `ServiceBusyException`, `AppConfig`, `AppConfigTest` |
| TASK-005 | DONE | `NoteValidator`, `ValidationException`, `NoteValidatorTest` (code points, emoji boundary) |
| TASK-006 | DONE | `Json` (strict Gson adapter), `NoteRequest`, `MalformedRequestException`, `JsonTest` |
| TASK-007 | DONE | `Database`, `DatabaseTest` |
| TASK-008 | DONE | `NoteRepository`, `JdbcNoteRepository`, `JdbcNoteRepositoryTest` |
| TASK-009 | DONE | idempotent create in `JdbcNoteRepository`, `PayloadHash`, `JdbcNoteRepositoryIdempotencyTest` |
| TASK-010 | DONE | `NoteService`, `FakeNoteRepository`, `NoteServiceTest` |
| TASK-011 | DONE | `RequestGuard`, `ErrorMapper`, `SecurityHeaders`, `RequestRejectedException`, `RequestGuardTest`, `ErrorMapperTest` |
| TASK-012 | DONE | `NotesServer`, `StaticResourceHandler`, `StaticResourceHandlerTest` |
| TASK-013 | DONE | `NotesApiHandler` (verified through TASK-015) |
| TASK-014 | DONE | `Main`, `NotesApplication` (extracted factory), `NotesApplicationTest` |
| TASK-015 | DONE | `NotesApiIntegrationTest` (45 test cases including parameterised ones) |
| TASK-016 | DONE | `IdempotencyConcurrencyTest`; 10 consecutive isolated runs, all exit 0 |
| TASK-017 | DONE | `PersistenceRestartTest` |
| TASK-018 | DONE | `index.html`, `style.css` |
| TASK-019 | DONE | `app.js`; grep check recorded below |
| TASK-020 | PENDING USER/MANUAL | checklist prepared below; no browser check was performed |
| TASK-021 | PARTLY DONE | final `mvn test` run and `git status` check done; run instructions and limitations recorded below; README not edited (needs user approval) |

## TASK-003: pom

Previous `pom.xml` content (untracked, so recorded here): properties `maven.compiler.source` 26, `maven.compiler.target` 26, `project.build.sourceEncoding` UTF-8; no dependencies, no plugins.

Applied exactly the approved set: `maven.compiler.release` 26 (replaces source/target); `com.h2database:h2` 2.5.252 (runtime); `com.google.code.gson:gson` 2.15.0; `org.junit.jupiter:junit-jupiter` 5.14.4 (test); `maven-compiler-plugin` 3.15.0; `maven-surefire-plugin` 3.5.4. Nothing else.

Command: `mvn -B test` against the boilerplate. Exit code 0, BUILD SUCCESS (compiler 3.15.0 with `release 26`, surefire 3.5.4, no tests yet).

## Final test run (actual)

| Command | Exit code | Result |
|---|---|---|
| `mvn -B test` (final run, after all code changes) | 0 | Tests run: 188, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS |

Per class (from that run): AppConfigTest 12, NotesApplicationTest 2, DatabaseTest 7, JdbcNoteRepositoryIdempotencyTest 9, JdbcNoteRepositoryTest 11, PersistenceRestartTest 1, NoteServiceTest 8, NoteValidatorTest 17, ErrorMapperTest 5, IdempotencyConcurrencyTest 2, JsonTest 38, NotesApiIntegrationTest 45, RequestGuardTest 18, StaticResourceHandlerTest 13.

History of earlier runs, not hidden:

- First full run: exit 1, 188 tests, 2 failures and 1 error. Causes were test-code defects, fixed in the tests only: the test helper `TestApp.jsonString` did not escape tab characters (it produced invalid JSON that the strict parser correctly rejected), and `JdbcNoteRepositoryIdempotencyTest.tearDown` threw a NullPointerException when a test did not open a database. No production code changed for these.
- Second full run: exit 0, 188 tests, 0 failures.
- Concurrency loop: `mvn -B -q test -Dtest=IdempotencyConcurrencyTest` run 10 times in a row, each exit 0 (2 tests each, H2 default lock timeout, no assertion weakened, no 503 seen). The formal loop for the verification stage is still to be re-run by the verifier.
- The test output contains ERROR/SEVERE log lines from the deliberate 500 tests (`ErrorMapperTest`, `unexpectedFailureGivesGeneric500...`); they hold the exception class and frames only, no note content.

Not tested automatically (as planned): browser UI behaviour, cross-browser compatibility, the 2 s timing target.

## Smoke check of `Main` (TASK-014, outside the unit tests)

Started `org.example.Main` on port 18080 with a database in a temp directory, then stopped the process and deleted the temp directory. Observed: `GET /` 200 `text/html; charset=utf-8`; `GET /app.js` 200 `text/javascript; charset=utf-8`; `GET /api/notes` 200 `[]`; `POST /api/notes` 201. A second instance on the same port exited with code 1 and logged `Startup failed: BindException: Address already in use: bind`. The log showed the resolved absolute database path. No stray process was left (the only remaining `java.exe` was IntelliJ's Maven runner). Not checked: clean shutdown through the shutdown hook (the process was stopped forcefully), which stays on the manual list. An earlier attempt of this smoke check failed only because my manual classpath was mangled by the shell; it exposed no application defect other than the two below.

Two defects found during the smoke check and fixed in `Main`: the startup message formatted the port as `18,080` (locale grouping; now `String.valueOf`), and a startup failure logged no cause (now logs the cause chain class and message, which contains no note content because no request has been served yet).

JDK server timeout properties (open item from TASK-002): inspected with `javap` on `sun.net.httpserver.ServerConfig`. `sun.net.httpserver.maxReqTime` and `sun.net.httpserver.maxRspTime` exist (default -1, no limit). `Main` sets both to 30 seconds unless already set. The effect on a stalled client was not tested (no experiments, by instruction).

## Requirement traceability (implementation to REQ)

| REQ | Implemented in | Tests |
|---|---|---|
| REQ-001, 002, 004 | `NoteService`, `NotesApiHandler`, `JdbcNoteRepository`, UI | `NoteServiceTest`, `JdbcNoteRepositoryTest`, `NotesApiIntegrationTest` |
| REQ-003 | `JdbcNoteRepository.createIdempotent`, `PayloadHash`, UI key handling | `JdbcNoteRepositoryIdempotencyTest`, `NotesApiIntegrationTest`, `IdempotencyConcurrencyTest` |
| REQ-005..013 | handler, service, `app.js` | `NotesApiIntegrationTest`, `NoteServiceTest`; UI items manual |
| REQ-014..016 | `NoteValidator`, column sizes, CHECK constraints | `NoteValidatorTest`, `JdbcNoteRepositoryTest`, `NotesApiIntegrationTest` |
| REQ-017, 019, 024 | `app.js`, `index.html`, `style.css` | manual (TASK-020 pending) |
| REQ-018 | `Database`, `JdbcNoteRepository` | `DatabaseTest`, `PersistenceRestartTest` |
| REQ-021, 023, 026 | `RequestGuard`, `ErrorMapper`, `SecurityHeaders`, `Json`, `NotesServer` | `RequestGuardTest`, `ErrorMapperTest`, `JsonTest`, `NotesApiIntegrationTest`, `StaticResourceHandlerTest` |
| REQ-022 | package layout `org.example.notes.*` | review |
| REQ-025 | JUnit 5 suite, fixed `TestClock`, unique in-memory names, port 0 | all tests |
| REQ-027, 028 | pom set, project structure | `mvn test` |

## Deviations and interpretations (for the reviewer)

1. Missing JSON fields (TASK-006): `Json.parseNoteRequest` returns `null` for an absent `title` or `description` instead of throwing `MalformedRequestException`; `NoteValidator` then reports "required" for the named field (400 VALIDATION_FAILED). This follows the TASK-006 description ("mapped to the validation error, REQ-015") and REQ-015. The acceptance list wording "each rejected with `MalformedRequestException`" also lists missing fields; the end-to-end result is still a 400 naming the field. `JsonTest` asserts null for missing fields and the API test asserts the 400 body. Flagged because the two plan sentences conflict.
2. `Database` gained an overload `inMemory(name, lockTimeoutMillis)` so the lock-timeout test in TASK-009 is short and deterministic (the concurrency test uses the H2 default). The lock-timeout check accepts H2 error code 50200 or SQLState HYT00 (H2 reports the plan's "50200" as the vendor error code).
3. `NotesApplication` (new, in `org.example.notes`) is the extracted wiring factory allowed by TASK-014; it owns shutdown order (server stop, then `Database.close()`). An extra overload `stop(int graceSeconds)` is used by tests for fast teardown.
4. Small types not named in the plan: `CreateResult`, `NoteRequest`, `RequestRejectedException`, `PersistenceException`, `ServiceBusyException`, `PayloadHash`. All fit the approved layering; no new dependency.
5. `HEAD` responses carry no body (the JDK server rejects body writes for HEAD); `HEAD` on API paths still returns 405 with `Allow`.
6. Executor threads of `NotesServer` are daemon threads; the JVM stays alive through the non-daemon HttpServer dispatcher thread.
7. H2 is opened without user or password (H2 default local user). No credentials exist in code or config.
8. No other pom, plugin or dependency change; no README edit; `.gitignore` untouched in this stage.

## Files

New source (`src/main/java/org/example/`): `notes/NotesApplication.java`; `notes/config/AppConfig.java`; `notes/model/{Note,NoteInput,CreateResult,NotFoundException,ConflictException,ServiceBusyException}.java`; `notes/validation/{NoteValidator,ValidationException}.java`; `notes/persistence/{Database,NoteRepository,JdbcNoteRepository,PayloadHash,PersistenceException}.java`; `notes/service/NoteService.java`; `notes/web/{Json,NoteRequest,MalformedRequestException,RequestRejectedException,RequestGuard,ErrorMapper,SecurityHeaders,StaticResourceHandler,NotesApiHandler,NotesServer}.java`.

Replaced: `Main.java` (IntelliJ boilerplate). Modified: `pom.xml`.

New resources: `src/main/resources/static/{index.html,style.css,app.js}`.

New tests (`src/test/java/org/example/notes/`): `TestClock`, `NotesApplicationTest`, `PersistenceRestartTest`, `config/AppConfigTest`, `validation/NoteValidatorTest`, `persistence/{DatabaseTest,JdbcNoteRepositoryTest,JdbcNoteRepositoryIdempotencyTest}`, `service/{FakeNoteRepository,NoteServiceTest}`, `web/{TestApp,JsonTest,RequestGuardTest,ErrorMapperTest,StaticResourceHandlerTest,NotesApiIntegrationTest,IdempotencyConcurrencyTest}`.

Run artifacts: this file and `state.json` (implementation fields only).

## TASK-019 static check

`grep -nE "innerHTML|outerHTML|insertAdjacentHTML|document\.write|eval\(|new Function|onclick|onsubmit|onerror|onload"` over `src/main/resources/static/*`: no match (exit 1). A second grep of `index.html` for inline script bodies, `style=` attributes and `on...=` handlers: no match (exit 1). The page loads `/app.js` and `/style.css` from the same origin, as the CSP requires.

## TASK-021: run instructions, limitations, repository check

Run: in IntelliJ, run `org.example.Main` (the Maven import provides H2 and Gson), then open `http://localhost:8080/`. Settings: `-Dnotebook.port=<1..65535>` (default 8080), `-Dnotebook.db.path=<path without .mv.db>` (default `./data/notebook`, resolved to an absolute path and logged at startup; paths containing `;` or `"` are rejected). Tests: `"C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.0.1\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" -B test` from the project directory.

Accepted limitations (for the PR package): L-1 late retry after delete can recreate the note; L-2 last write wins with two tabs; L-3 any local process can use the API and read the unencrypted H2 file; L-4 `localhost` may try `::1` first (server binds 127.0.0.1); L-5 no automated UI tests; L-6 idempotency keys never cleaned up, id gaps tolerated. Additional factual points: the JDK `HttpServer` timeout properties are set to 30 s but their effect was not tested; a stop uses a 5 s grace period.

`git status --short` after the final run: only the previously untracked project files plus `pom.xml` and `src/`; no `data/`, `*.mv.db`, `*.trace.db`, `.env` or `.mcp.json` entries (`.mcp.json.example` is the pre-existing template). The `data/` directory does not exist in the project. `target/` is ignored.

## TASK-020: manual checklist (PENDING, to be executed by the user; nothing below has been run)

Start the app, open `http://localhost:8080/` in Chrome, Edge and Firefox (A-009). Record Pass/Fail/Skipped per browser.

| # | Check | REQ | Chrome | Edge | Firefox |
|---|---|---|---|---|---|
| 1 | Empty list shows the "You have no notes yet" message | REQ-005 | pending | pending | pending |
| 2 | Create a note: success message, list shows it, form resets | REQ-001, 002 | pending | pending | pending |
| 3 | Double-click Create quickly: exactly one note | REQ-003 | pending | pending | pending |
| 4 | Empty title, empty description, whitespace only, 101-character title, 2001-character description: message next to the field, form values kept | REQ-014, 015, 017 | pending | pending | pending |
| 5 | Stop the server, submit: generic error message, form values kept; restart the server, submit again: success | REQ-017 | pending | pending | pending |
| 6 | Click a note title: detail panel with title, multi-line description, timestamps | REQ-006 | pending | pending | pending |
| 7 | Edit from the list: form pre-filled; save: "Note updated.", list updated | REQ-008, 009 | pending | pending | pending |
| 8 | Edit the note shown in the detail panel: panel shows the new data after save | REQ-007 | pending | pending | pending |
| 9 | Delete: confirm dialog Cancel sends nothing and the note stays; OK deletes with a message | REQ-011, 012 | pending | pending | pending |
| 10 | Delete the note shown in the detail panel: panel closes | REQ-007 | pending | pending | pending |
| 11 | Delete a note in another tab, then update or delete it in the first: "Note not found." and the list refreshes | REQ-010, 013 | pending | pending | pending |
| 12 | XSS text as title and description (`<script>alert(1)</script>`, `<img src=x onerror=alert(1)>`): displayed as text, no alert | REQ-023 | pending | pending | pending |
| 13 | 409 path (resubmit after a lost response with changed content): hard to trigger from the UI; try via a lost-response simulation or record "skipped" | REQ-003, 017 | pending | pending | pending |
| 14 | Restart the app: notes are still listed | REQ-018 | pending | pending | pending |
| 15 | Each operation (create, list, view, edit, delete) completes in under 2 s with the local dataset | REQ-020 | pending | pending | pending |
| 16 | Browser console shows no CSP or script errors on load | REQ-019, 024 | pending | pending | pending |
| 17 | Stop the process (Ctrl+C or IDE stop): log shows a clean exit; restart opens the same data | F-18 | pending | n/a | n/a |
| 18 | Second instance on the same port exits non-zero with a clear message (also seen in the smoke check above) | REQ-026 | pending | n/a | n/a |

## Remaining work

- TASK-020: manual browser checklist (user).
- TASK-021: README run section only if the user approves editing README; the formal 10-run concurrency loop and verification evidence belong to the verifier stage.
- Next stage: code-reviewer.

## Iteration 2 changes (code review iteration 2 of 3)

Scope: C-1/F-01 and F-07 only. F-02, F-03, F-04, F-06 remain accepted documented limitations; F-05 no UI change.

| Item | Change | File |
|------|--------|------|
| C-1 / F-01 (API) | New test `updateWithMissingFieldsReportsExactlyTheMissingFieldsAndKeepsTheNote`: PUT with missing title, missing description and `{}` each assert HTTP 400, `VALIDATION_FAILED`, the exact field set (title only; description only; both) and that the re-read note is byte-identical. Create loop tightened: each single-field body asserts the other field is absent | `src/test/java/org/example/notes/web/NotesApiIntegrationTest.java` |
| C-1 / F-01 (service) | New test `updateWithMissingFieldsReportsExactlyTheMissingFieldsAndKeepsTheNote`: `ValidationException.fields().keySet()` equals {title}, {description}, {title, description}; no repository call; stored note unchanged | `src/test/java/org/example/notes/service/NoteServiceTest.java` |
| F-07 | `NotesApplication.stop(int)` now calls `server.stop` in `try` and `database.close()` in `finally` (order kept, exception not swallowed) | `src/main/java/org/example/notes/NotesApplication.java` |

F-07 test: not added. The server is created inside `NotesApplication.start` and the constructor is private, so a throwing server cannot be injected deterministically without a production seam or a new dependency. Existing `NotesApplicationTest` (start/stop/idempotent stop) covers the normal path.

Test evidence (IntelliJ Maven 3, `mvn.cmd -B ...`):
- Targeted: `-Dtest=NotesApiIntegrationTest,NoteServiceTest,NotesApplicationTest -B test`, exit 0, Tests run: 57, Failures 0, Errors 0, Skipped 0 (NotesApplicationTest 2, NoteServiceTest 9, NotesApiIntegrationTest 46).
- Full: `mvn -B test`, exit 0, Tests run: 190, Failures 0, Errors 0, Skipped 0, BUILD SUCCESS (was 188; +2 new tests).
- SEVERE log lines in output come from tests that deliberately trigger the 500 path.

No dependency, pom, README or UI change. Nothing staged, committed or pushed.
