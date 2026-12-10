---
run_id: "20261124-191246"
stage: code-review
agent: code-reviewer
status: approved
verdict: approved
inputs:
  - docs/runs/20261124-191246/01-requirements.md
  - docs/runs/20261124-191246/03-architecture.md
  - docs/runs/20261124-191246/04-design-review.md
  - docs/runs/20261124-191246/05-plan.md
  - docs/runs/20261124-191246/06-implementation.md
  - pom.xml
  - .gitignore
  - src/main/java/**
  - src/main/resources/static/**
  - src/test/java/**
iteration: 2
created: "2026-11-25"
---

# Code Review

## 1. Review Summary

Iteration 1 of 3. Read-only review of the full implementation (no source, test, pom or README file was changed by this review; no commit, push or experiment was run).

Verdict: **approved with conditions**. There are no blocking findings, no critical or high findings, and no security defect. The implementation is a faithful, well-layered realisation of the approved architecture: strict Gson adapter, validate-before-persist, DB-enforced idempotency, textContent-only UI with a strict CSP, loopback bind with Host/Origin/media-type guards, and a pinned dependency set that matches the Gate 2b approval exactly.

One medium finding (F-01) is a test gap against the user-confirmed validation behaviour on the update path. It is a small test-only addition and is the condition for the verifier stage. The remaining findings are low or informational and non-blocking.

Evidence: the last recorded run (06-implementation.md, "Final test run") is `mvn -B test`, exit 0, 188 tests, 0 failures, 0 errors, 0 skipped. This review did not re-run the suite; that figure is the developer's recorded result, not a result produced by this review. I read the tests and found no sleeps, no wall-clock reads, no fixed ports, unique in-memory database names, `@TempDir` for file databases, and a fixed `TestClock`; the concurrency test uses a latch barrier with bounded waits.

User-confirmed behaviour check (missing title, missing description, both missing):

| Case | Create (code) | Create (test) | Update (code) | Update (test) |
|---|---|---|---|---|
| Missing title | `Json` returns null, `NoteValidator.check` puts `title`, 400 VALIDATION_FAILED with `fields.title` | `NotesApiIntegrationTest` `createValidationErrors...` (`{"description":"d"}`, asserts `"title":` present); `NoteValidatorTest.nullFieldsAreTreatedAsMissing` (exact key set) | Same service/validator path (`NoteService.update` validates first) | **Not tested at API level for missing title; field name not asserted for any update case (F-01)**. `NoteServiceTest` covers only empty title |
| Missing description | `fields.description` | `{"title":"t"}` asserts `"description":`; validator test exact key set | Same path | Only `{"title":"only"}` is sent, and only `VALIDATION_FAILED` is asserted, not the field (F-01) |
| Both missing | both fields in one response | `bothInvalidFieldsAreReportedTogether` (`{}`, asserts both messages); `NoteValidatorTest.bothInvalidFieldsAreReported` | Same path | **Not tested on update (F-01)** |

Conclusion: the code does the right thing in all three cases on create and update because both go through the single `NoteValidator.validate` call (`NoteService.java:25, 38`). Create is tested for all three; update is not tested for all three.

## 2. Files Reviewed

- `pom.xml`, `.gitignore`
- Main: `Main.java`, `notes/NotesApplication.java`, `config/AppConfig.java`, `model/*` (Note, NoteInput, CreateResult, NotFoundException, ConflictException, ServiceBusyException), `validation/{NoteValidator,ValidationException}`, `persistence/{Database,NoteRepository,JdbcNoteRepository,PayloadHash,PersistenceException}`, `service/NoteService`, `web/{Json,NoteRequest,MalformedRequestException,RequestRejectedException,RequestGuard,ErrorMapper,SecurityHeaders,StaticResourceHandler,NotesApiHandler,NotesServer}`
- Resources: `static/index.html`, `static/app.js`, `static/style.css` (CSS only checked for `style=`/external references: none in HTML)
- Tests (14 classes plus helpers): test names and the assertions relevant to REQ-025, validation, update path, idempotency, concurrency and determinism; full reading of `IdempotencyConcurrencyTest`, the validation parts of `NotesApiIntegrationTest`, `NoteValidatorTest`, `NoteServiceTest`, `JsonTest` (missing/malformed cases)
- Run artifacts: `01-requirements.md`, `03-architecture.md`, `04-design-review.md`, `06-implementation.md`; `05-plan.md` was not re-read in full (06 reproduces the task mapping and the deviations)

Repository check (`git status --short`): everything is untracked as expected (no commits). Listed: `.claude/ .gitignore .mcp.json.example CLAUDE.md README.md architecture.md design-review.md docs/ impl-plan.md pom.xml requirements.md src/`. No `data/`, `*.mv.db`, `*.trace.db`, `.env` or `.mcp.json`; `git check-ignore` confirms `.mcp.json` and `data/x.mv.db` are ignored; `target/` and `.idea/` are ignored. `README.md` has a last-modified time of 2026-11-12, earlier than every file touched in this session (2026-11-24/25), so it was not touched by this work. Since nothing is tracked, content equality with an earlier version cannot be proven with git; the timestamp is the evidence.

## 3. Checklist

| Review Area | Status | Findings |
|---|---|---|
| Correctness | Pass with notes | REQ-001..018 implemented as designed. Limits counted in code points; trimmed values stored; newest-first order with id tiebreak; 200 replay vs 201 create. Minor: F-02, F-03, F-05 |
| Security | Pass | No defect found. textContent only, CSP, loopback bind, Host check on all routes, Origin and media-type on writes, prepared statements, 32 KB stream-level cap, no content in logs, no secrets. Residual items are the accepted limitations (section 6) |
| Error handling | Pass with notes | One front-controller catch, single envelope, generic 500, exchange closed in `finally`. F-03 (lock timeout on update/delete is 500, not 503), F-07 (stop not exception-safe) |
| Test coverage | Pass with conditions | Strong and deterministic. Gap: F-01 (update-path missing-field cases). UI is manual (L-5), TASK-020 pending |
| Code clarity | Pass | Small classes, clear names, javadoc states rationale. F-04 |
| DRY | Pass with notes | Limits live in `AppConfig`; schema sizes derive from them. Duplicate `;`/`"` check is intentional (F-08) |
| Dependency safety | Pass | Exactly the approved set (section 7) |

Requirement coverage (code and automated test, or manual):

| REQ | Result |
|---|---|
| REQ-001, 002, 004, 005, 006, 008 to 013 | Implemented (service, handler, UI). API behaviour tested. UI-only parts (message text, empty message, pre-filled form, confirm cancel) verified by code reading only; manual TASK-020 pending |
| REQ-003 | Implemented in `JdbcNoteRepository.createIdempotent` (DB primary key, SQLState 23505, lock-timeout retry once then 503, replay lookup on a fresh connection after rollback) and the UI key lifecycle. Tested: repository idempotency tests, API replay/409, latch-based concurrency test (8 threads, one 201, one row in each table) |
| REQ-007 | UI re-fetches list after create, update and delete; re-fetches the detail panel after update; closes it after delete (`app.js:302-327, 329-356`). Manual only |
| REQ-014..016 | Implemented and tested on create; update path partly tested (F-01) |
| REQ-017 | Form values and key kept on 400 and on network error (`app.js:293-299, 311-314`); manual only |
| REQ-018 | `DB_CLOSE_DELAY=-1`, per-operation connections, `SHUTDOWN` via `Database.close()`; `DatabaseTest`, `PersistenceRestartTest` |
| REQ-019, 020, 024 | Manual only (pending). No automated evidence by design |
| REQ-021 | Strict JSON adapter tests, malformed/oversize/415/405/404 API tests, server-keeps-serving tests |
| REQ-022 | Layered packages; web to service to persistence, dependencies point one way |
| REQ-023, 026 | Confirm dialog, validate-before-persist, Origin/media-type/Host checks, loopback bind |
| REQ-025 | Deterministic JUnit 5 suite; Not Found, invalid input, missing field cases present (update gap F-01) |
| REQ-027, 028 | HTML/CSS/JS, Java, H2, Maven; pom change equals the approved set |

## 4. Findings

Classification: **Blocking** = must be fixed before approval. **Non-blocking** = does not stop approval. Items marked "Condition" are non-blocking but must be done (or consciously waived by the user) before the verifier closes the run.

| Finding ID | Severity | Blocking | File / Location | Description | Impact | Recommendation |
|---|---|---|---|---|---|---|
| F-01 | Medium | No (Condition C-1) | `src/test/java/org/example/notes/web/NotesApiIntegrationTest.java:150-167` (`updateValidationErrorsLeaveStoredDataUnchanged`); `src/test/java/org/example/notes/service/NoteServiceTest.java:59-68`; also `NotesApiIntegrationTest.java:117-138` | The user-confirmed behaviour (missing title names title; missing description names description; both missing names both) is tested on create but not fully on update. The update test sends `{"title":"only"}` and asserts only `VALIDATION_FAILED`, not which field is named. There is no update test for missing title, nor for `{}` (both). `NoteServiceTest` update cases cover only empty title and an over-long description. The create loop asserts that the expected field is present but not that the other field is absent, so a regression that always reports both fields would pass the single-field cases | A regression on the update path (for example reporting the wrong or both fields) would not be caught. Code is correct today; the guard is missing | Add a parameterised API test for `PUT` with `{"description":"d"}`, `{"title":"t"}`, `{}` asserting status 400, `VALIDATION_FAILED`, the exact set of field names in the response (title only, description only, both), and that the stored note is unchanged. Add the same three cases to `NoteServiceTest` using `ValidationException.fields().keySet()`. Tighten the create loop to assert the other field name is absent |
| F-02 | Low | No | `src/main/java/org/example/notes/web/NotesApiHandler.java:72` (also `:115`) | An unknown path under `/api/notes` (for example `/api/notes/`, `/api/notesfoo`) throws `NotFoundException("Not found.")`, which `ErrorMapper.java:33-35` maps to code NOT_FOUND and message "Note not found." (the message text passed in is ignored). The static handler uses `RequestRejectedException(404, "NOT_FOUND", "Not found.")` for unknown paths, so the same unknown-route situation has two messages | Misleading message for a route that is not a note. Status code (404) is correct and matches the architecture | Throw `new RequestRejectedException(404, "NOT_FOUND", "Not found.")` for unknown routes (and keep `NotFoundException` for missing notes). Optional: use it in `parseId` only when the id is out of range |
| F-03 | Low | No | `src/main/java/org/example/notes/persistence/JdbcNoteRepository.java:101-129`, `:97` | (a) A lock timeout in `update` or `delete` is wrapped as `PersistenceException` and returned as 500 INTERNAL_ERROR, while the same condition on create is 503 SERVICE_BUSY. (b) In `createIdempotent`, if both attempts find a unique violation but no stored key row (note deleted twice in the window), the loop exits and throws `ServiceBusyException` with a null cause (`lockTimeout` was never set) | (a) Inconsistent but harmless for a single-user app. (b) Very unlikely; the result (503) is acceptable but its cause is empty for diagnosis | (a) Reuse `isLockTimeout` in `update`/`delete` and throw `ServiceBusyException`. (b) Pass a descriptive message or a cause; no behaviour change needed |
| F-04 | Low | No | `src/main/java/org/example/notes/persistence/NoteRepository.java:20`, `JdbcNoteRepository.java:64-71` | `create(NoteInput)` (non-idempotent) is not used by `NoteService` or any production code path; the service only calls `createIdempotent`. It exists for tests | Dead production surface that a future caller could use and bypass the idempotency guard | Remove it and have repository tests use `createIdempotent` with generated keys, or keep it package-visible/test-only and document why |
| F-05 | Low | No | `src/main/resources/static/app.js:318-323`, `:249-260`, `:161-171` | UI edge cases: (a) a 404 on update shows the error and refreshes the list but leaves the form in edit mode for a note that no longer exists, so a second submit gives 404 again until the user presses Cancel; (b) clicking Edit while a half-typed new note is in the form replaces the draft without warning; (c) `loadList` has no ordering guard, so two overlapping responses could render an older list last | (a) Confusing but safe, no data change (REQ-010 satisfied). (b) Possible loss of unsaved input. (c) Theoretical on localhost | (a) On 404 for an update, call `resetForm()`. (b) Optional: confirm or ignore when the form is dirty. (c) Optional: ignore a response if a newer request started |
| F-06 | Low | No | `src/main/java/org/example/notes/validation/NoteValidator.java:35-43`, `web/Json.java:97-112` | Only NUL and unpaired surrogates are rejected. Other control characters (for example U+0001, bidi override U+202E) are accepted and stored | No injection risk: output is `textContent`/JSON-escaped and SQL is parameterised. A title containing bidi controls could display oddly | Accept as is, or reject C0 control characters except tab, CR and LF. Do not change without a requirement; record as an observation |
| F-07 | Low | No | `src/main/java/org/example/notes/NotesApplication.java:57-60` | `stop(int)` calls `server.stop` then `database.close()` without `try/finally`. If `server.stop` throws, `SHUTDOWN` is skipped and the file database is not closed deterministically | Only affects an abnormal shutdown; H2 still closes the file at JVM exit | Wrap in `try { server.stop(...) } finally { database.close(); }` |
| F-08 | Informational | No | `config/AppConfig.java:71-74`, `persistence/Database.java:34-36` | The `;` and `"` path check exists in both places, and the `AppConfig` record has a public canonical constructor that skips the check | Intentional defence in depth (the architecture requires `Database` not to trust its caller); minor duplication | No action; optionally move the check to one shared helper |
| F-09 | Informational | No | `src/main/java/org/example/Main.java:14-16` | `sun.net.httpserver.maxReqTime` and `maxRspTime` are JDK-internal properties set to 30 s. They exist in `ServerConfig` on JDK 26.0.2 (per the developer's `javap` check) but are not a supported API and may change between JDKs. Effect on a stalled client is not verified (documented limitation (a)) | A stalled client could hold one of 8 pool threads if the timeout does not work as assumed | Verify in the verifier stage or keep the documented limitation (section 6) |
| F-10 | Informational | No | `NoteService.java:37-40` | `update` validates before checking existence, so an invalid body for a nonexistent id gives 400, not 404 | None; matches the architecture ("validate first") and A-007; REQ-010 is satisfied for valid input | No action |

No Critical, High or blocking findings.

## 5. Missing Tests

| ID | Gap | Priority |
|---|---|---|
| F-01 | Update path: missing title, missing description, both missing, with the field name asserted, at API and service level; tightening of the create assertions to exclude the other field | Condition C-1 |
| T-2 | No automated UI tests (accepted limitation L-5); TASK-020 manual checklist (18 rows, all "pending") has not been run. REQ-007 (panel refresh), REQ-017, REQ-019, REQ-020 timing, REQ-024 and the 409 UI path rest on manual evidence that does not exist yet | Verifier stage must record actual results or mark them "not executed" |
| T-3 | Lock-timeout on update/delete (F-03a) has no test; create lock timeout is tested | Optional |
| T-4 | Clean shutdown via the JVM shutdown hook and the effect of the 30 s timeouts are not tested | Documented limitation / manual checklist row 17 |

## 6. Security Concerns

No new vulnerability found. Controls verified in code: loopback IPv4 bind (`NotesServer.java:30`), exact Host match on every request including static (`RequestGuard.checkHost`, `StaticResourceHandler.java:42`), Origin check on POST/PUT/DELETE including `Origin: null` rejection, strict media-type match, Idempotency-Key pattern, stream-level body cap with `readNBytes(max+1)`, strict Gson reader plus duplicate/unknown/non-string/BOM/NUL/unpaired-surrogate rejection, prepared statements everywhere, CSP with `script-src 'self'`, `frame-ancestors 'none'`, `nosniff`, `Cache-Control: no-store` on API responses, `textContent` and `.value` only in `app.js` (no `innerHTML`; `index.html` has no inline script, handler or `style=`), generic 500 with only class and top frames logged (`ErrorMapper.logUnexpected`), no credentials or tokens in source, config or pom (grep for password, secret, token, key found only test fixture text and Gson `JsonToken`). `.mcp.json` and database files are git-ignored and absent.

Documented limitations to carry into the PR package (not defects):

- **(a) Server timeouts, unverified.** `Main` sets `sun.net.httpserver.maxReqTime` and `maxRspTime` to 30 seconds. The properties exist (per the developer's `javap` inspection), but their effect on a stalled client was not tested, so slow-client resistance is unverified. The pool is 8 daemon threads on loopback only. See F-09.
- **(b) No database credentials, unencrypted file (ties to L-3).** H2 is opened with the default local user and no password. No credentials exist in code or configuration, so nothing can be leaked, but the H2 file at `./data/notebook.mv.db` is unencrypted and any local process or user can call the API (no authentication, REQ-026) or read the file. Accepted as L-3.
- Also accepted and unchanged: L-1 late retry after delete recreates the note; L-2 last write wins; L-4 `localhost` may try `::1` first; L-5 no automated UI tests; L-6 idempotency keys never cleaned up. The Origin check intentionally passes requests with no Origin header (non-browser clients), consistent with L-3.

## 7. Dependency Concerns

`pom.xml` contains exactly the Gate 2b set and nothing else: `maven.compiler.release` 26 (replaces source/target), `com.h2database:h2` 2.5.252 (runtime), `com.google.code.gson:gson` 2.15.0 (compile), `org.junit.jupiter:junit-jupiter` 5.14.4 (test), `maven-compiler-plugin` 3.15.0, `maven-surefire-plugin` 3.5.4. No unapproved dependency, plugin or Java release change; only `web/Json` imports Gson; the application code uses only JDBC from H2 (runtime scope is correct). All versions resolved and built (the recorded run is exit 0). I did not run a vulnerability scan and make no claim about known CVEs for these versions; if a scan is wanted it should be done by the verifier stage with an approved tool.

## 8. Required Corrections

Condition C-1 (Medium, test only): resolve F-01. Small, no production change, no new dependency.

Optional, may be bundled in the same developer pass if the user agrees (each is low risk): F-02, F-03, F-04, F-05(a), F-07. If any production code is changed, only that diff needs a short re-check (iteration 2). F-06, F-08, F-09, F-10 need no change (F-06 is an observation).

Verifier stage must: run the full suite and record actual output; run the 10-run concurrency loop (formal loop still outstanding per 06); record the TASK-020 manual results or mark them not executed; record the documented limitations (a) and (b) in the PR package.

## 9. Final Recommendation

- Status: approved
- Verdict: approved with conditions (condition C-1 = F-01; no blocking findings)
- Iteration: 1 of 3
- Unresolved critical: 0. High: 0. Medium: 1 (F-01, non-blocking condition). Low: 6 (F-02 to F-07). Informational: 3 (F-08, F-09, F-10).
- Test evidence referenced: developer's recorded `mvn -B test`, exit 0, 188 tests, 0 failures, 0 errors, 0 skipped. Not re-executed by this review.
- Next agent: `developer` for C-1 (test-only addition, plus optional low items), then `verifier-release`. If the user prefers not to wait, the verifier may proceed and record F-01 as an accepted test gap, but that is the user's call.

---

# Iteration 2 (of max 3)

Scope: focused, read-only re-check of C-1/F-01 and F-07, plus a check for unintended changes. No source, test, pom or README file was modified by this review; nothing was staged, committed or pushed. The full suite was not re-run: the developer's recorded result (`mvn -B test`, exit 0, 190 tests, 0 failures, 0 errors, 0 skipped; targeted run of 57 tests, exit 0) is quoted, not reproduced by this review.

## I2-1. Resolution status of iteration 1 findings

| ID | Severity | Status | Evidence |
|---|---|---|---|
| F-01 (C-1) | Medium | **Resolved** | See I2-2 |
| F-07 | Low | **Resolved in code; no test (residual gap R-1)** | See I2-3 |
| F-02 | Low | Accepted by user as documented limitation | Unchanged |
| F-03 | Low | Accepted by user as documented limitation | Unchanged |
| F-04 | Low | Accepted by user as documented limitation | Unchanged |
| F-06 | Low | Accepted by user as documented limitation | Unchanged |
| F-05 | Low | Reported only, no UI change (user decision) | See I2-4 |
| F-08, F-09, F-10 | Informational | No action required | Unchanged |

## I2-2. C-1 / F-01 verification

API test `NotesApiIntegrationTest.updateWithMissingFieldsReportsExactlyTheMissingFieldsAndKeepsTheNote` (lines 146-172). It creates a note, captures the stored body via GET, then sends three PUTs:

- `{"description":"d"}`: asserts 400, `VALIDATION_FAILED`, `"title":"Title is required."` present, `"description":"` absent (exactly {title}); re-reads the note and asserts equality with the captured body.
- `{"title":"t"}`: asserts 400, `VALIDATION_FAILED`, `"description":"Description is required."` present, `"title":"` absent (exactly {description}); stored note re-compared.
- `{}`: asserts 400, `VALIDATION_FAILED`, both messages present; stored note re-compared.

Service test `NoteServiceTest.updateWithMissingFieldsReportsExactlyTheMissingFieldsAndKeepsTheNote` (lines 72-93): `ValidationException.fields().keySet()` equals `Set.of("title")`, `Set.of("description")`, `Set.of("title","description")` for (null,"d"), ("t",null), (null,null), with the message text asserted for the single-field cases; asserts the fake repository call count is unchanged and the stored note equals the original, directly and via `service.get`.

Create loop (`createValidationErrorsNameTheFieldAndStoreNothing`, lines 131-141) now asserts that the other field is absent for every body except `{}`.

Assessment: the field sets are asserted exactly (presence of the expected field(s) plus absence of the other, at API level by string match, at service level by exact key set), and unchanged storage is asserted at both levels. The API-level absence check is a substring match on `"field":"`, which is adequate for the fixed error envelope. C-1 is satisfied.

## I2-3. F-07 verification

`NotesApplication.stop(int)` (lines 57-63):

```java
try { server.stop(graceSeconds); } finally { database.close(); }
```

- `database.close()` is always attempted, in a `finally`.
- Order is kept: server stops first, database closes second.
- The original exception is not swallowed: there is no catch. If `database.close()` itself also throws, that exception would replace the original one (standard `finally` behaviour, no `addSuppressed`). I regard this as acceptable for shutdown and not a finding; recorded here for completeness.
- The failure path in `start` (lines 40-43) is unchanged and is out of scope.

Residual gap R-1: no deterministic test exists that proves `Database.close()` runs when `server.stop` throws. The server is created inside `NotesApplication.start` and the constructor is private, so no throwing server can be injected without a production seam. `NotesApplicationTest` covers only the normal start/stop and idempotent stop. Accepted as a documented gap; the code change is three lines and verified by reading.

## I2-4. F-05 current behaviour (reported only, UI unchanged)

`src/main/resources/static/app.js` was last modified 2026-11-25 00:58, before this iteration's edits (01:12), and was not changed. Current behaviour:

- (a) A 404 on update shows the error and refreshes the list, but the form stays in edit mode for a note that no longer exists. A second submit returns 404 again until the user presses Cancel.
- (b) Clicking Edit overwrites an unsaved draft in the form without warning.
- (c) `loadList` has no response-ordering guard; with overlapping requests an older list response could render last (theoretical on localhost).

No data is changed or lost on the server in any case. To be listed under Known Limitations in the PR package.

## I2-5. Unintended-change check

- `pom.xml`: modified 00:48, before this iteration; the content matches the Gate 2b set (h2 2.5.252, gson 2.15.0, junit-jupiter 5.14.4, compiler plugin 3.15.0, surefire 3.5.4). No new dependency or plugin.
- `README.md`: last modified 2026-11-12, untouched.
- UI files (`app.js`, `index.html`, `style.css`): last modified 00:57-00:58, untouched in this iteration.
- Files modified in the iteration window (01:12): only `NotesApplication.java`, `NotesApiIntegrationTest.java`, `NoteServiceTest.java`, plus `06-implementation.md` (01:13) and `state.json`/`07-code-review.md` (01:08).
- `git status --short` lists only the expected top-level untracked entries; nothing outside the project directory is referenced. Since nothing is tracked, equality with the earlier version is evidenced by timestamps, not by a diff.

## I2-6. Remaining findings

None new. No Critical, High or blocking findings. Open items, all non-blocking: R-1 (no F-07 test), the user-accepted F-02, F-03, F-04, F-06, and F-05 (reported only). Earlier T-2 (manual TASK-020 checklist not executed), T-3 and T-4 stand.

## I2-7. Final recommendation (iteration 2)

- Status: approved
- Verdict: approved (condition C-1 resolved; F-07 resolved in code with residual test gap R-1)
- Iteration: 2 of 3
- Test evidence referenced: developer's recorded `mvn -B test`, exit 0, 190 tests, 0 failures, 0 errors, 0 skipped. Not re-executed by this review.
- Next agent: `verifier-release`. It must run the full suite and record actual output, run the 10-run concurrency loop, record TASK-020 results or mark them not executed, and carry the documented limitations (timeouts unverified, unencrypted file DB, L-1 to L-6, F-02 to F-06, R-1) into the PR package.
