---
run_id: "20261218-115807"
stage: implementation-planning
agent: implementation-planner
status: approved
gate2_approval: "user 2026-12-18 (relayed by coordinator): accept all defaults and approve"
inputs:
  - docs/runs/20261218-115807/01-requirements.md (approved, Gate 1 passed 2026-12-18)
  - docs/runs/20261218-115807/03-architecture.md (iteration 2, submitted)
  - docs/runs/20261218-115807/04-design-review.md (iteration 2, approved by reviewer, conditions C-1..C-7)
  - pom.xml and src/** (existing structure, read only)
iteration: 1
created: "2026-12-18"
---

# Implementation Plan: Notes Application rebuild (run 20261218-115807)

Status: **submitted**. Gate 2 approval is pending. Nothing in this plan has been executed. No build, test or git command was run while planning. Base commit and clean-tree facts below were verified by the orchestrator on 2026-12-18 and are re-verified by TASK-001 before any file is overwritten.

Abbreviations: `M/` = `src/main/java/org/example/notes/`, `R/` = `src/main/resources/`, `T/` = `src/test/java/org/example/notes/`, `TR/` = `src/test/resources/`. REQ, D-n, R-n, DR-nnn, C-n refer to the requirements, architecture and design review.

## 1. Overview

The plan rebuilds the Notes application in place (RB-Q1) against REQ-001..REQ-034. It follows the approved architecture (layered Spring Boot monolith, static SPA, JSON API under `/api/notes`, file H2 `./data/notes-v2` for the app, in-memory or `@TempDir` H2 for tests). It has 12 tasks. Every task delivers its code together with its REQ-traced tests (C-1 d).

Fixed facts:

- **Base commit: `b254568af46af1e7fd131435be57d71a718e40a4`** (branch `claude-project`). `git status --porcelain src pom.xml` was clean on 2026-12-18 (orchestrator). TASK-001 repeats this check before the first overwrite (C-1 a). If `src/` is not clean, implementation stops and the user is told.
- No change to `pom.xml`, the Java release (26), dependencies, Maven plugins, package `org.example.notes` or the Maven layout. No dependency is added (gson stays unused, D-12).
- Only 3 files may be deleted, and only after Gate 2 approval: `M/ClockConfig.java`, `M/web/JsonConfig.java`, `T/web/StrictJsonTest.java`. No moves, no renames, no destructive git operations (`reset`, `checkout --`, `clean`, force push, branch deletion). The old versions stay in git history.
- Content that ends up identical to the existing code is acceptable when it is written against the REQ IDs and traced (C-2, DR-017).
- No push and no PR in this stage. Gate 3 governs that.
- C-4 (real-data safeguard, D-19) binds every later stage: **no stage starts the application on `./data/notes-v2`, and no stage opens, copies, reads, modifies or deletes `data/notes-v2.mv.db`, without the user's explicit approval of that specific action.** All evidence comes from tests on in-memory or `@TempDir` databases. `mvn spring-boot:run` and `java -jar` are not used by any stage.
- C-7 (create check order) is a hard rule for TASK-005: `@RequestHeader(required = false)` for `Idempotency-Key`, body `@Valid @RequestBody`, no `@Validated` on `NoteController`, no constraint annotations on controller parameters, key check as first statement of `create`. The code reviewer checks this explicitly.
- C-5: the 409 browser scenario (TASK-011) records whether the real (`route.fetch()` then `route.abort()`) or the simulated (`route.fulfill`) path ran, and why.
- C-6: TASK-002 widens the validator Javadoc limitation note and adds the documenting "passes" case (U+FE0F alone). Log tests (TASK-005) use sentinel-absence assertions only and never assert an empty log for a 405.

## 2. Implementation Sequence

Order: TASK-001 -> TASK-002 -> TASK-003 -> TASK-004 -> TASK-005 -> TASK-006 -> TASK-007 -> TASK-008 -> TASK-009 -> TASK-010 -> TASK-011 -> TASK-012.

```
TASK-001 preflight
  -> TASK-002 model, validation, request DTO (compile-safe)
  -> TASK-003 persistence (+ ClockConfig delete, test properties)   \
  -> TASK-004 service                                                 > compile group
  -> TASK-005 web core (+ JsonConfig, StrictJsonTest delete)         /
  -> TASK-006 local request filter and main properties
  -> TASK-007 API/storage/context/guard tests
  -> TASK-008 performance test
  -> TASK-009 frontend + static UI guard test
  -> TASK-010 browser test support + launch tests
  -> TASK-011 browser UI scenarios
  -> TASK-012 implementation checkpoint and evidence record
```

Compile note (R-P1): TASK-003 changes the repository port, which breaks `NoteService` until TASK-004, and the controller until TASK-005. The module is expected to compile again at the end of TASK-005. The developer implements TASK-003..TASK-005 in order and executes the tests of those tasks once the module compiles (end of TASK-005), then records the result per task. Old test files that still do not compile at that point may be overwritten early, but only if they are in the Files list for Gate 2 (no other file may be touched).

## 3. Task Breakdown

| Task ID | Title | Requirement IDs | Priority | Dependencies | Status |
|---|---|---|---|---|---|
| TASK-001 | Preflight: verify base commit and clean `src/` | REQ-032, REQ-033 (req. 9a, C-1, C-4) | P0 | Gate 2 | pending, blocked until Gate 2 |
| TASK-002 | Model, text validation, request DTO and validation tests | REQ-002, REQ-007, REQ-008, REQ-024, REQ-025, REQ-026, REQ-032 | P0 | TASK-001 | pending, blocked until Gate 2 (D-16, D-6) |
| TASK-003 | Persistence layer, schema comments, test properties; delete `ClockConfig.java` | REQ-002, REQ-005, REQ-006, REQ-007, REQ-014, REQ-020, REQ-027 | P0 | TASK-002 | pending, blocked until Gate 2 (D-4, D-5) |
| TASK-004 | Service layer and fingerprint | REQ-002, REQ-005, REQ-006, REQ-008, REQ-014, REQ-017, REQ-020, REQ-023 | P0 | TASK-003 | pending, blocked until Gate 2 (D-4) |
| TASK-005 | Web core: controller, error mapping, API contract; delete `JsonConfig.java`, `StrictJsonTest.java` | REQ-001..REQ-008, REQ-013, REQ-014, REQ-017, REQ-020, REQ-023..REQ-028, REQ-031 | P0 | TASK-004 | pending, blocked until Gate 2 (D-4, D-8, D-9) |
| TASK-006 | Local request filter and main `application.properties` | REQ-031 (hardening: CON-001, no REQ), REQ-002 (config) | P1 | TASK-005 | pending, blocked until Gate 2 (D-7) |
| TASK-007 | API, restart, context, isolation and package-structure tests | REQ-001..REQ-028, REQ-031, REQ-032, REQ-033 | P0 | TASK-006 | pending, blocked until Gate 2 |
| TASK-008 | Performance test | REQ-030 | P1 | TASK-007 | pending, blocked until Gate 2 |
| TASK-009 | Rebuilt frontend and static UI guard test | REQ-001, REQ-003..REQ-012, REQ-015, REQ-016, REQ-018..REQ-022, REQ-026, REQ-028, REQ-029, REQ-033, REQ-034 | P0 | TASK-005 (contract); sequenced after TASK-008 | pending, blocked until Gate 2 |
| TASK-010 | Browser test support and browser launch tests | REQ-034, REQ-031 | P1 | TASK-009 | pending, blocked until Gate 2 |
| TASK-011 | Browser UI scenarios including 409 recovery | REQ-001..REQ-029, REQ-031, REQ-033, REQ-034 | P1 | TASK-009, TASK-010 | pending, blocked until Gate 2 |
| TASK-012 | Implementation checkpoint and evidence record | REQ-030, REQ-031, REQ-032, REQ-034 | P1 | TASK-001..TASK-011 | pending, blocked until Gate 2 |

Priority counts: P0 = 7 (TASK-001..005, 007, 009), P1 = 5 (TASK-006, 008, 010, 011, 012), P2 = 0, P3 = 0. Total = 12.

## 4. Task Details

Every task is blocked until Gate 2 approval ("Gate 2 only"). Tasks marked "Gate 2 decision" are additionally conditional on a specific user choice. Each task lists the alternative if the user picks the other option.

### TASK-001: Preflight

- Description: Re-verify the base commit and a clean `src/` and `pom.xml`. Record the result in `06-implementation.md`. No source file is changed.
- Files or components affected: none (read-only git checks; writes only `docs/runs/20261218-115807/06-implementation.md` and `state.json` through the orchestrator).
- Related requirements: REQ-032, REQ-033 (data safety), requirements section 9a, C-1(a), C-4.
- Dependencies: Gate 2 approved.
- Acceptance criteria:
  - `git rev-parse HEAD` is `b254568af46af1e7fd131435be57d71a718e40a4`, or the difference is reported to the user and implementation stops.
  - `git status --porcelain src pom.xml` prints nothing. If it prints anything, implementation stops and the user decides.
  - The record states that no stage starts the app on `./data/notes-v2` (C-4).
- Tests required: none (verification task). Evidence is the recorded command output.
- Complexity: S
- Blocked: Gate 2 only.

### TASK-002: Model, text validation, request DTO

- Description: Write `Note`, new `NoteSummary`, `NonBlankText`, `NonBlankTextValidator` (blank = whitespace, Unicode space separator, Cf, Cc; D-16), `NoteRequest` (`@NonBlankText`, `@Size` 100/1000) and `NotesApplication`, with `NoteRequestValidationTest`. Keep public signatures compatible with the existing code so the module still compiles. Add the C-6 Javadoc limitation note ("letter, mark, symbol, surrogate and unassigned code points count as content") and a documenting passing case (U+FE0F alone).
- Files or components affected: `M/NotesApplication.java` (overwrite), `M/model/Note.java` (overwrite), `M/model/NoteSummary.java` (new), `M/validation/NonBlankText.java` (overwrite), `M/validation/NonBlankTextValidator.java` (overwrite), `M/web/NoteRequest.java` (overwrite), `T/web/NoteRequestValidationTest.java` (overwrite).
- Related requirements: REQ-002, REQ-007, REQ-008, REQ-024, REQ-025, REQ-026, REQ-032; BR-001, BR-002; Q-004, Q-011.
- Dependencies: TASK-001.
- Acceptance criteria:
  - Null, empty, spaces, tabs, line breaks only, NBSP and U+2003 are rejected for title and description.
  - Invisible-only values (U+200B, U+FEFF, U+0000, U+00AD, a mix of U+200B, NBSP and tab) are rejected (D-16 option a).
  - Passing values: `"a"` followed by U+200B, descriptions with inner line breaks, an emoji ZWJ sequence, U+FE0F alone (documenting case, DR-018).
  - Lengths 100 and 1000 pass, 101 and 1001 fail. Values are not trimmed.
  - Each failing field is reported under its own field name `title` or `description`.
  - `NoteSummary` is an immutable record `(long id, String title)`.
- Tests required: `NoteRequestValidationTest` (plain `Validator`, no Spring). Method names or `@DisplayName` carry REQ IDs; Javadoc lists REQ IDs.
- Complexity: S
- Blocked: Gate 2 decisions D-16 and D-6.
  - D-16 default is option (a). If the user picks option (b) (treat only whitespace and Unicode space separators as blank; Cf and Cc count as content): the validator drops the Cf and Cc rule, the invisible-only cases move from "rejected" to documented "passes" cases, and the Javadoc states the limitation. No other task changes. R-2 then no longer applies.
  - D-6 (new file `NoteSummary.java`): if the user rejects it, return to the architect, because the title-only list payload (REQ-007) needs another design (architecture revision and a new design review pass). TASK-003, TASK-004, TASK-005 and TASK-009 would change.

### TASK-003: Persistence layer

- Description: Rewrite the repository port (no unkeyed `insert`; adds `findAllSummaries`, newest first), `IdempotentInsert`, and `JdbcNoteRepository` (parameterised SQL through `JdbcClient`; keyed insert in one `TransactionTemplate` transaction; on a duplicate key roll back, re-read, one retry if the winner vanished; `created_at` bound as `LocalDateTime.now(ZoneOffset.UTC)`; single-statement update and delete). Reword `schema.sql` comments only; DDL statements stay byte-identical. Rewrite `TR/application.properties` keeping the in-memory URL. Delete `ClockConfig.java` (D-5).
- Files or components affected: `M/persistence/NoteRepository.java`, `M/persistence/IdempotentInsert.java`, `M/persistence/JdbcNoteRepository.java`, `R/schema.sql`, `TR/application.properties` (all overwrite); `M/ClockConfig.java` (**delete**); `T/persistence/JdbcNoteRepositoryTest.java` (overwrite).
- Related requirements: REQ-002, REQ-005, REQ-006, REQ-007, REQ-014, REQ-020, REQ-027; Q-006, RB-Q5, D-3, D-5.
- Dependencies: TASK-002.
- Acceptance criteria:
  - `git diff` of `schema.sql` shows comment lines only; the two `CREATE TABLE IF NOT EXISTS` statements are unchanged.
  - Nothing references `Clock` or `ClockConfig` after the change (search confirms) before the file is deleted.
  - Insert then read back returns the stored values; `findAllSummaries` is ordered by id descending; update and delete return false on 0 rows.
  - Keyed insert replay returns `created=false` with the stored fingerprint; concurrent same-key insert gives one note row, one key row, equal note ids, exactly one `created=true`; deleting the note removes the key row (cascade).
  - DB backstop constraints throw `DataIntegrityViolationException`.
  - `created_at` lies between UTC "now" captured before and after the insert (bracketing).
  - Test properties use `jdbc:h2:mem:`; no test opens `./data`.
- Tests required: `JdbcNoteRepositoryTest` (`@JdbcTest`, real `schema.sql`, bounded waits per architecture 11.1: `await(10, SECONDS)` asserted `true`; no `Thread.sleep`).
- Complexity: M
- Blocked: Gate 2 decisions D-4 and D-5.
  - D-5 (delete `ClockConfig.java`): if the user does not approve the deletion, the file stays unchanged as an unused bean (disposition becomes "keep"; the code reviewer notes dead code under REQ-032). If the user instead wants the 24-hour purge restored, that is an architecture change and returns to the architect and design review.
  - D-4 (mandatory key): if the user picks option (b) (optional key, unkeyed create stays), the port keeps an unkeyed `insert`, `JdbcNoteRepositoryTest` adds unkeyed cases, and this task needs an architecture revision (D-4 and section 7 change) before it starts.

### TASK-004: Service layer

- Description: Rewrite `NoteService` (`create(key, title, description) -> CreateResult`, `list`, `get`, `update`, `delete`; `NoteNotFoundException` on absent id; `IdempotencyConflictException` when a key is reused with different content), the fingerprint (lowercase hex SHA-256 over version byte `0x01`, then per field a 4-byte big-endian UTF-16 length and each code unit as 2 bytes big-endian; D-17), `CreateResult`, both exceptions, the hand-written `FakeNoteRepository`, and `NoteServiceTest`.
- Files or components affected: `M/service/NoteService.java`, `M/service/CreateResult.java`, `M/service/NoteNotFoundException.java`, `M/service/IdempotencyConflictException.java`, `T/service/NoteServiceTest.java`, `T/service/FakeNoteRepository.java` (all overwrite).
- Related requirements: REQ-002, REQ-005, REQ-006, REQ-008, REQ-014, REQ-017, REQ-020, REQ-023; Q-003, D-17.
- Dependencies: TASK-003.
- Acceptance criteria:
  - Same key and same content returns the stored note with `created=false`; same key with different content throws `IdempotencyConflictException`.
  - Fingerprint is deterministic and 64 lowercase hex characters. `("a\u0000b","c")` vs `("a","b\u0000c")`, `("ab","")` vs `("a","b")`, and two different lone surrogates give different fingerprints. The formerly colliding pair with the same key gives 409, not a replay.
  - `get`, `update`, `delete` on an absent id throw `NoteNotFoundException` and change nothing.
  - Exception messages carry ids only, never note text.
- Tests required: `NoteServiceTest` with `FakeNoteRepository` (no DB, no Spring).
- Complexity: M
- Blocked: Gate 2 decision D-4.
  - D-17 (fingerprint change and R-12) is a behaviour note for the user, not a choice. If the user wants the old fingerprint kept, the architecture (D-17) must change first and DR-006 returns.
  - D-4 option (b): service keeps an unkeyed `create(title, description)`; needs architecture revision first (as TASK-003).

### TASK-005: Web core (controller, DTO use, error mapping)

- Description: Rewrite `NoteController` (REST mapping and status codes; `POST` returns 201 with `Location` or 200 on replay; list returns `{id,title}`; `PUT` validates before the existence check; `DELETE` returns 204), `InvalidIdempotencyKeyException`, `ApiError` (with `fieldErrors`), `GlobalExceptionHandler` (one error shape; 415 standard; no integrity-to-400 mapping; logging policy D-18), and `LocalMockMvcConfig`. Delete `JsonConfig.java` and `StrictJsonTest.java` (D-8). Implement the create check order exactly as architecture section 7 (C-7): header `required = false`, key check as first statement, no `@Validated`, no parameter constraints.
- Files or components affected: `M/web/NoteController.java`, `M/web/InvalidIdempotencyKeyException.java`, `M/web/ApiError.java`, `M/web/GlobalExceptionHandler.java`, `T/web/NoteControllerTest.java`, `T/web/GlobalExceptionHandlerTest.java`, `T/web/LocalMockMvcConfig.java` (all overwrite); `M/web/JsonConfig.java`, `T/web/StrictJsonTest.java` (**delete**).
- Related requirements: REQ-001..REQ-008, REQ-013, REQ-014, REQ-017, REQ-020, REQ-023, REQ-024..REQ-028, REQ-031 (API side); D-4, D-8, D-9, D-15, D-18.
- Dependencies: TASK-004.
- Acceptance criteria:
  - `NoteControllerTest` has one case per create check-order row: (a) missing key + invalid body -> 400 with non-empty `fieldErrors` naming the field; (b) malformed key + invalid body -> 400 with `fieldErrors`; (c) missing key + valid body -> 400, message mentions `Idempotency-Key`, `fieldErrors` empty; (d) empty key and pattern-violating key + valid body -> same as (c); (e) missing key + malformed JSON -> 400 unreadable; (f) missing key + `text/plain` -> 415. In (a)..(f) `verifyNoInteractions(service)`.
  - Valid create -> 201 with `Location: /api/notes/{id}`; replay -> 200; conflict -> 409.
  - List body has exactly `id` and `title` per entry.
  - `PUT` with invalid body and a nonexistent id -> 400 (validation first); valid body and nonexistent id -> 404.
  - `GlobalExceptionHandlerTest`: `ApiError` shape for 400, 404, 405, 409, 415, 500; no stack trace or SQL in the body; a service-thrown `DataIntegrityViolationException` -> 500 "Internal server error"; with `OutputCaptureExtension`, a sentinel note text in the exception message, in a validation-failed title and in malformed JSON is absent from the captured log, and the exception class name is present. No assertion of an empty log for 405 (C-6, DR-020).
  - No `@Validated` on `NoteController` and no constraint annotation on controller parameters (C-7); a search confirms.
  - Nothing else in `src/` references `JsonConfig` before it is deleted.
- Tests required: `NoteControllerTest` (MockMvc, `@MockitoBean NoteService`), `GlobalExceptionHandlerTest` (MockMvc, mocked service, `OutputCaptureExtension`). Malformed-JSON cases that lived in `StrictJsonTest` are covered here and in TASK-007.
- Complexity: L
- Blocked: Gate 2 decisions D-4 and D-8; D-9 is a behaviour note.
  - D-8: if the user does not approve deleting `JsonConfig.java` and `StrictJsonTest.java`, both stay unchanged ("keep"), strict coercion remains, and the loose-coercion behaviour change disappears. The handler code does not otherwise change. Re-run `StrictJsonTest` as part of this task.
  - D-9 (415 instead of 400): not a choice in the architecture. If the user wants the old 400 mapping kept, the architect must revise D-9 first.
  - D-4 option (b): controller accepts a missing key as an unkeyed create; check-order table rows 5 and the (c)/(d) tests change; needs architecture revision first.

### TASK-006: Local request filter and main configuration

- Description: Rewrite `LocalRequestFilter` (Host must be `127.0.0.1` or `localhost` on the real port; for unsafe methods any Origin must be the local origin; sets CSP `default-src 'self'; frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, and `Cache-Control: no-store` on `/api/**`; otherwise 400 `ApiError`). Rewrite `application.properties` with **all property values unchanged** (in particular `spring.datasource.url=jdbc:h2:file:./data/notes-v2`, `server.address=127.0.0.1`, `notes.allowed-hosts`); only comments change; no `logging.level` override. This is security hardening traced to CON-001 and project security rules (no REQ, D-7).
- Files or components affected: `M/web/LocalRequestFilter.java`, `R/application.properties`, `T/web/LocalRequestFilterTest.java`, `T/web/FilterRandomPortTest.java` (all overwrite).
- Related requirements: CON-001, CON-004, REQ-002 (configuration unchanged), REQ-031 (rejection is a defined 400, not a crash); `.claude/rules/security.md`.
- Dependencies: TASK-005.
- Acceptance criteria:
  - `git diff` of `application.properties` shows no change to any property key or value; only comments (verified by reading the diff).
  - Allowed and rejected Host and Origin cases, the three headers, and `Cache-Control: no-store` only on `/api/**` are asserted.
  - `FilterRandomPortTest` runs the full app on a random port with an in-memory database and the JDK `HttpClient`.
  - No test reads `./data`.
- Tests required: `LocalRequestFilterTest` (MockMvc with explicit Host, Origin, port), `FilterRandomPortTest`.
- Complexity: M
- Blocked: Gate 2 decision D-7.
  - If the user chooses to drop the filter (D-7 option b): the architecture and design review must be revised first, because deleting `LocalRequestFilter.java`, `LocalRequestFilterTest.java` and `FilterRandomPortTest.java` goes beyond the 3 approved deletions and needs a new explicit approval. TASK-006 would then only rewrite `application.properties` (without `notes.allowed-hosts` only if the user approves), and TASK-007 `ContextLoadsTest` plus `LocalMockMvcConfig` lose their Host dependence.

### TASK-007: API, restart, context, isolation and package-structure tests

- Description: Write the full-stack tests. `NotesApiIntegrationTest` (random port, in-memory H2, JDK `HttpClient`): end-to-end CRUD, REQ-005 double submit and retry give one note while deliberate identical content gives two, missing key + valid body -> 400 and count unchanged, 409 recovery (K+A -> 201; K+B -> 409, count unchanged; new key + B -> 201; both notes listed), invalid create and invalid update leave data unchanged, 404 paths, recovery after invalid and malformed input. `PersistenceRestartTest`: two app starts on a file DB in `@TempDir`, plus one case that pre-creates the DB with the existing DDL and rows and then starts the rebuilt app on it (never `./data`). `ContextLoadsTest`, `TestIsolationTest` (datasource URL is `jdbc:h2:mem:`), `PackageStructureTest` (layer rules of architecture section 2).
- Files or components affected: `T/NotesApiIntegrationTest.java`, `T/PersistenceRestartTest.java`, `T/ContextLoadsTest.java`, `T/TestIsolationTest.java`, `T/PackageStructureTest.java` (all overwrite).
- Related requirements: REQ-001..REQ-028 (API side), REQ-031, REQ-032, REQ-033; CON-001, CON-004, Q-006, RB-Q5.
- Dependencies: TASK-006.
- Acceptance criteria:
  - Each listed scenario has an assertion on stored data (read back through the API or the repository), not only on status codes.
  - Context binds to `127.0.0.1`; multipart and the H2 console are off.
  - `TestIsolationTest` fails if any datasource URL is not `jdbc:h2:mem:`; no test passes a path under `./data`.
  - `PackageStructureTest` enforces: `web` does not use `persistence`; `service` does not use `web`; `persistence` does not use `service` or `web`; `model` and `validation` use no other application package.
  - No sleeps; bounded waits only; tests independent of order and of each other's data.
- Tests required: the five classes above are the tests of this task.
- Complexity: L
- Blocked: Gate 2 only. (If D-4 option b is chosen, the missing-key scenario changes; see TASK-005.)

### TASK-008: Performance test

- Description: Write `PerformanceTest`: full stack over HTTP, file DB in `@TempDir`, 1000 notes seeded through the repository (not timed). For each of create, list, view, update and delete: 20 warm-up iterations (discarded), 20 measured iterations; assert the maximum is below 2000 ms (the REQ-030 limit, not a tuned value). Print min, median and max per operation to the test output for the verifier.
- Files or components affected: `T/PerformanceTest.java` (overwrite).
- Related requirements: REQ-030; A-004.
- Dependencies: TASK-007.
- Acceptance criteria: five operations measured; threshold 2000 ms; raw timings in the output; never opens `./data`.
- Tests required: this is the test.
- Complexity: S
- Blocked: Gate 2 only.

### TASK-009: Rebuilt frontend and static UI guard test

- Description: Rebuild the UI. `index.html` (create/edit form with `maxlength` 100/1000, per-field message slots, Save and Cancel, success region `role=status`, error region `role=alert`, details panel, list, empty-state message), `style.css`, `app.js` (IIFE, `"use strict"`, no inline script or style, `textContent` only, no `innerHTML`). Behaviour: title-only list newest first; View, Edit (fresh `GET /api/notes/{id}` pre-fill), Delete with `window.confirm` and no request on cancel; one `Idempotency-Key` per create submission (`crypto.randomUUID()` with a `getRandomValues` hex fallback); Save disabled while in flight; refresh after each change; typed values kept on 400, 409, 5xx and network failure; on 409 a new key and a list refresh; on 2xx a new key and cleared form; keys kept on 400, 5xx and network failure; success messages only on 2xx; empty state only after a successful empty list. `favicon.svg` is kept unchanged. Rewrite `StaticUiGuardTest`.
- Files or components affected: `R/static/index.html`, `R/static/app.js`, `R/static/style.css` (overwrite); `R/static/favicon.svg` (**keep unchanged**); `T/StaticUiGuardTest.java` (overwrite).
- Related requirements: REQ-001, REQ-003..REQ-012, REQ-015, REQ-016, REQ-018..REQ-022, REQ-026, REQ-028, REQ-029, REQ-033, REQ-034; CON-007.
- Dependencies: TASK-005 (API contract); sequenced after TASK-008.
- Acceptance criteria:
  - `StaticUiGuardTest`: no `innerHTML`, no inline `<script>` body, no `style=` attributes, `maxlength` 100 and 1000 present, no timestamp, search or paging UI.
  - List entries render the title only.
  - Behaviour above is implemented; it is proven by TASK-011 in a real browser.
  - REQ-029 (usability) is reviewed qualitatively at code review (Q-012). The guard test only supports it.
- Tests required: `StaticUiGuardTest` here; browser behaviour tests in TASK-011.
- Complexity: L
- Blocked: Gate 2 only. (Depends on D-6 only through the `{id,title}` list contract.)

### TASK-010: Browser test support and launch tests

- Description: Rewrite the Playwright support classes and launch tests. `BrowserMatrix`: Playwright Firefox and Chromium builds are required (launch failure fails the run); installed Chrome (`chrome` channel) and Edge (`msedge` channel) are optional (absent -> recorded skip with reason). `BrowserReport` writes one line per entry (browser, ran or skipped, reason). Chromium is never reported as Chrome or Edge evidence. `BrowserLaunchPolicyTest` has no browser. All tests carry the JUnit tag `browser` except `BrowserLaunchPolicyTest`, which needs no browser.
- Files or components affected: `T/browser/BrowserTestSupport.java`, `T/browser/BrowserSession.java`, `T/browser/BrowserSpec.java`, `T/browser/BrowserMatrix.java`, `T/browser/BrowserReport.java`, `T/browser/BrowserLaunchTest.java`, `T/browser/BrowserLaunchPolicyTest.java` (all overwrite).
- Related requirements: REQ-034, REQ-031 (console errors fail a test); D-13, Q-010.
- Dependencies: TASK-009.
- Acceptance criteria:
  - `BrowserLaunchPolicyTest`: a required browser failing to launch is a failure; an optional one is a recorded skip; Chromium is never reported as Chrome or Edge.
  - Each browser entry loads the page (`BrowserLaunchTest`).
  - The app under test uses the in-memory test DB on a random port; state is reset through the API; no `./data` access.
  - No fixed waits; Playwright web-first assertions with an explicit timeout.
- Tests required: `BrowserLaunchPolicyTest` (non-browser, runs in the first suite), `BrowserLaunchTest` (tag `browser`).
- Complexity: M
- Blocked: Gate 2 only. First Playwright run downloads browsers (R-5).

### TASK-011: Browser UI scenarios including 409 recovery

- Description: Write `NotesUiBrowserTest`: create with success message and list entry; empty state; title-only list newest first; view details; edit pre-fill and update; validation messages per field with values kept and a corrected resubmit succeeding; double-click Save stores one note; delete confirm and cancel; 404 on edit and delete of a note removed through the API; list refreshed after each change. **409 recovery scenario (DR-002, C-5):** a Playwright route handler lets the first create POST reach the server (`route.fetch()`), then aborts the response to the page (lost response). The test edits the values and saves again (same key, different content, real 409), asserts the alert is shown, no success message, both fields still hold the edited values, and the list shows the first note. Then Save again succeeds, with the success message and the edited note in the list. Implement the real path first. Use the simulated fallback (`route.fulfill` with a 409 `ApiError` on the second POST, named as simulated in the test name) only if the real path demonstrably fails, and record the reason in `06-implementation.md`.
- Files or components affected: `T/browser/NotesUiBrowserTest.java` (overwrite).
- Related requirements: REQ-001..REQ-029, REQ-031, REQ-033, REQ-034; REQ-005, REQ-028.
- Dependencies: TASK-009, TASK-010.
- Acceptance criteria:
  - Each scenario above is a separate test whose name or `@DisplayName` carries its REQ IDs.
  - The 409 scenario states in its output and in `06-implementation.md` whether it is "real 409" or "simulated 409", never both.
  - Dialog handlers accept or dismiss `window.confirm` explicitly in each browser (R-9).
  - No console errors allowed.
- Tests required: this is the test (tag `browser`).
- Complexity: L
- Blocked: Gate 2 only.

### TASK-012: Implementation checkpoint and evidence record

- Description: Run the full non-browser suite, then the browser suite (C-1 e), with the commands in section 7. Record command, exit code, test counts, failures and skipped checks in `06-implementation.md`, without altering results. Map tasks to files changed and to the Gate 2 file list. Confirm the three deletions are the only deletions and that `pom.xml` and `data/` are untouched.
- Files or components affected: none in `src/`. Writes `docs/runs/20261218-115807/06-implementation.md`.
- Related requirements: REQ-030, REQ-031, REQ-032, REQ-034 (evidence); C-1, C-4.
- Dependencies: TASK-001..TASK-011.
- Acceptance criteria:
  - `git status --porcelain` shows changes only in files listed in section 6 (plus `docs/runs/`). `pom.xml` is unchanged. `git diff --name-status` shows `D` only for the 3 approved files and `A` only for `NoteSummary.java`; no `R` (rename) entries.
  - Every command output is recorded as it appeared. A test that was not executed is recorded as skipped, never as passed.
  - Chrome and Edge are reported as skipped when their channel did not run.
- Tests required: none new.
- Complexity: S
- Blocked: Gate 2 only.

## 5. Dependency Order

| Task | Depends on | Reason |
|---|---|---|
| TASK-001 | Gate 2 | Safety check before any overwrite (C-1 a) |
| TASK-002 | TASK-001 | Model, validator and DTO are used by every upper layer |
| TASK-003 | TASK-002 | Repository uses `Note`, `NoteSummary` |
| TASK-004 | TASK-003 | Service uses the repository port |
| TASK-005 | TASK-004 | Controller uses the service and `NoteRequest` |
| TASK-006 | TASK-005 | Filter returns `ApiError`; properties apply to the full context |
| TASK-007 | TASK-006 | Full-stack tests need every main component |
| TASK-008 | TASK-007 | Reuses the full-stack test setup |
| TASK-009 | TASK-005 (and sequenced after TASK-008) | UI is a client of the API contract |
| TASK-010 | TASK-009 | Browsers load the rebuilt page |
| TASK-011 | TASK-009, TASK-010 | Scenarios need the UI and the support classes |
| TASK-012 | TASK-001..TASK-011 | Final evidence record |

Critical path: TASK-001 -> 002 -> 003 -> 004 -> 005 -> 006 -> 007 -> 009 -> 010 -> 011 -> 012. TASK-008 may run in parallel with TASK-009 if the developer prefers; the plan keeps it sequential.

## 6. Files Proposed for Deletion / Overwrite / New (Gate 2 approval list)

This is section 16 of `03-architecture.md`, file by file (52 rows: 51 existing files plus 1 new). Every row other than "Keep unchanged" needs explicit Gate 2 approval before it is touched (requirements section 9a). The "Task" column shows which task changes the file.

### 6.1 Main code and resources

| # | File | Disposition | Task |
|---|---|---|---|
| 1 | `M/NotesApplication.java` | Overwrite | TASK-002 |
| 2 | `M/ClockConfig.java` | **Delete** | TASK-003 |
| 3 | `M/model/Note.java` | Overwrite | TASK-002 |
| 4 | `M/model/NoteSummary.java` | **New** | TASK-002 |
| 5 | `M/validation/NonBlankText.java` | Overwrite | TASK-002 |
| 6 | `M/validation/NonBlankTextValidator.java` | Overwrite | TASK-002 |
| 7 | `M/persistence/NoteRepository.java` | Overwrite | TASK-003 |
| 8 | `M/persistence/JdbcNoteRepository.java` | Overwrite | TASK-003 |
| 9 | `M/persistence/IdempotentInsert.java` | Overwrite | TASK-003 |
| 10 | `M/service/NoteService.java` | Overwrite | TASK-004 |
| 11 | `M/service/CreateResult.java` | Overwrite | TASK-004 |
| 12 | `M/service/NoteNotFoundException.java` | Overwrite | TASK-004 |
| 13 | `M/service/IdempotencyConflictException.java` | Overwrite | TASK-004 |
| 14 | `M/web/NoteController.java` | Overwrite | TASK-005 |
| 15 | `M/web/NoteRequest.java` | Overwrite | TASK-002 |
| 16 | `M/web/ApiError.java` | Overwrite | TASK-005 |
| 17 | `M/web/GlobalExceptionHandler.java` | Overwrite | TASK-005 |
| 18 | `M/web/InvalidIdempotencyKeyException.java` | Overwrite | TASK-005 |
| 19 | `M/web/JsonConfig.java` | **Delete** | TASK-005 |
| 20 | `M/web/LocalRequestFilter.java` | Overwrite | TASK-006 |
| 21 | `R/application.properties` | Overwrite (property values unchanged; no framework DEBUG logging added) | TASK-006 |
| 22 | `R/schema.sql` | Overwrite (DDL statements unchanged; comments only) | TASK-003 |
| 23 | `R/static/index.html` | Overwrite | TASK-009 |
| 24 | `R/static/app.js` | Overwrite | TASK-009 |
| 25 | `R/static/style.css` | Overwrite | TASK-009 |
| 26 | `R/static/favicon.svg` | **Keep unchanged** | none |

### 6.2 Tests and test resources

| # | File | Disposition | Task |
|---|---|---|---|
| 27 | `TR/application.properties` | Overwrite (in-memory URL kept) | TASK-003 |
| 28 | `T/ContextLoadsTest.java` | Overwrite | TASK-007 |
| 29 | `T/TestIsolationTest.java` | Overwrite | TASK-007 |
| 30 | `T/PackageStructureTest.java` | Overwrite | TASK-007 |
| 31 | `T/StaticUiGuardTest.java` | Overwrite | TASK-009 |
| 32 | `T/NotesApiIntegrationTest.java` | Overwrite | TASK-007 |
| 33 | `T/PersistenceRestartTest.java` | Overwrite | TASK-007 |
| 34 | `T/PerformanceTest.java` | Overwrite | TASK-008 |
| 35 | `T/persistence/JdbcNoteRepositoryTest.java` | Overwrite | TASK-003 |
| 36 | `T/service/NoteServiceTest.java` | Overwrite | TASK-004 |
| 37 | `T/service/FakeNoteRepository.java` | Overwrite | TASK-004 |
| 38 | `T/web/NoteControllerTest.java` | Overwrite | TASK-005 |
| 39 | `T/web/GlobalExceptionHandlerTest.java` | Overwrite | TASK-005 |
| 40 | `T/web/NoteRequestValidationTest.java` | Overwrite | TASK-002 |
| 41 | `T/web/LocalRequestFilterTest.java` | Overwrite | TASK-006 |
| 42 | `T/web/FilterRandomPortTest.java` | Overwrite | TASK-006 |
| 43 | `T/web/LocalMockMvcConfig.java` | Overwrite | TASK-005 |
| 44 | `T/web/StrictJsonTest.java` | **Delete** | TASK-005 |
| 45 | `T/browser/NotesUiBrowserTest.java` | Overwrite | TASK-011 |
| 46 | `T/browser/BrowserLaunchTest.java` | Overwrite | TASK-010 |
| 47 | `T/browser/BrowserLaunchPolicyTest.java` | Overwrite | TASK-010 |
| 48 | `T/browser/BrowserTestSupport.java` | Overwrite | TASK-010 |
| 49 | `T/browser/BrowserSession.java` | Overwrite | TASK-010 |
| 50 | `T/browser/BrowserSpec.java` | Overwrite | TASK-010 |
| 51 | `T/browser/BrowserMatrix.java` | Overwrite | TASK-010 |
| 52 | `T/browser/BrowserReport.java` | Overwrite | TASK-010 |

### 6.3 Summary

| Disposition | Count | Files |
|---|---|---|
| Delete | 3 | `M/ClockConfig.java`, `M/web/JsonConfig.java`, `T/web/StrictJsonTest.java` |
| New | 1 | `M/model/NoteSummary.java` |
| Keep unchanged | 1 | `R/static/favicon.svg` |
| Overwrite | 47 | All other rows (22 main and resource files, 25 test and test-resource files) |
| Total existing | 51 | 3 delete + 1 keep + 47 overwrite |

Outside `src/`: no file is changed by the implementation tasks (`pom.xml`, `.gitignore`, `data/notes-v2.mv.db`, root documents and earlier runs are untouched). The only new files are the run artifacts under `docs/runs/20261218-115807/`. No moves, no renames, no destructive git operations.

## 7. Testing Plan and Verification Commands

Framework (existing, no new dependency): JUnit Jupiter, AssertJ, Mockito (`@MockitoBean`), MockMvc, `@WebMvcTest`, `@JdbcTest`, `@SpringBootTest`, `OutputCaptureExtension`, Playwright for Java 1.65.1. Determinism rules are those of architecture 11.1: no `Thread.sleep`, bounded awaits (`await(10, SECONDS)` asserted true), unique titles per test, in-memory or `@TempDir` databases, bracketing for time values, sentinel-absence log assertions, scheduling-independent concurrency assertions, warm-up and fixed iterations for timing.

Test delivery per task (C-1 d): TASK-002 `NoteRequestValidationTest`; TASK-003 `JdbcNoteRepositoryTest`; TASK-004 `NoteServiceTest`; TASK-005 `NoteControllerTest`, `GlobalExceptionHandlerTest`; TASK-006 `LocalRequestFilterTest`, `FilterRandomPortTest`; TASK-007 `NotesApiIntegrationTest`, `PersistenceRestartTest`, `ContextLoadsTest`, `TestIsolationTest`, `PackageStructureTest`; TASK-008 `PerformanceTest`; TASK-009 `StaticUiGuardTest`; TASK-010 `BrowserLaunchPolicyTest`, `BrowserLaunchTest`; TASK-011 `NotesUiBrowserTest`.

Commands. **These are run only in the implementation and verification stages. None was run during planning.** All run from the project root, none starts the app on `./data/notes-v2` (C-4).

| Step | Command | Purpose |
|---|---|---|
| Preflight (TASK-001) | `git rev-parse HEAD`; `git status --porcelain src pom.xml` | Base commit and clean tree |
| Per task | `mvn test -DexcludedGroups=browser -Dtest=<ClassNames> -Dsurefire.failIfNoSpecifiedTests=false` (after the module compiles, see section 2 note) | Execute the tests the task delivered |
| 1. Non-browser suite (TASK-012 and verification) | `mvn test -DexcludedGroups=browser` | Everything except Playwright tests. Run first (C-1 e) |
| 2. Browser suite (TASK-012 and verification) | `mvn test -Dgroups=browser` | Playwright tests, after step 1. First run downloads browsers (R-5) |
| Optional full run | `mvn test` | Both suites in one run |
| Diff check (TASK-012) | `git status --porcelain`; `git diff --name-status` | Only listed files changed; 3 `D`, no `R` |

Both `-DexcludedGroups` and `-Dgroups` are standard Surefire/JUnit Platform properties, so no `pom.xml` change is needed. If the existing pom configuration overrides them, the developer reports it and asks; no pom edit is made without approval. The verifier records for each command: the command, the exit code, test counts, failed tests and skipped checks (`.claude/rules/java-testing.md`). Chrome and Edge are reported "skipped" when their own channel did not run, even if Chromium passed. The 409 browser scenario is reported "real 409" or "simulated 409".

Not machine-verified: REQ-029 and REQ-032 are reviewed qualitatively at code review (Q-012).

## 8. Blocked Tasks and Gate 2 Decisions

### 8.1 Blocked status

All tasks are blocked until Gate 2 approval of this plan and the architecture. The following are additionally blocked until a specific user decision.

| Task | Blocked until | Decision | If the user picks the other option |
|---|---|---|---|
| TASK-002 | Gate 2 | D-16 (a or b), D-6 | D-16 (b): validator treats only whitespace and space separators as blank; invisible-only cases become documented "passes" cases; only TASK-002 changes. D-6 rejected: back to architect (list payload redesign) |
| TASK-003 | Gate 2 | D-4, D-5 | D-5 not approved: `ClockConfig.java` kept unchanged and unused (dead code noted at review). D-4 (b): architecture revision first |
| TASK-004 | Gate 2 | D-4 (and D-17 note) | D-4 (b): unkeyed `create` stays in the service; architecture revision first |
| TASK-005 | Gate 2 | D-4, D-8 (D-9 note) | D-8 not approved: `JsonConfig.java` and `StrictJsonTest.java` kept unchanged; strict coercion stays. D-4 (b): architecture revision first |
| TASK-006 | Gate 2 | D-7 | Filter dropped: architecture revision and design review first; deleting the filter and its 2 tests needs new explicit approval beyond the 3 deletions |
| Other tasks | Gate 2 only | none | none |

### 8.2 Decisions the user is asked to make at Gate 2 (C-3, architecture 17.3)

| # | Decision | Recommended (architecture) | Effect if the user chooses otherwise |
|---|---|---|---|
| 1 | **D-4**: mandatory `Idempotency-Key` on create (option a). API clients must send a key; missing key -> 400 | Option (a) | Option (b) optional key: an unkeyed create path remains; architect and design reviewer revise first |
| 2 | **D-7**: keep `LocalRequestFilter` as a retained security control (no REQ; traced to CON-001 and the security rules) | Keep | Drop: architecture revision; more deletions need approval |
| 3 | Approve the three deletions: `M/ClockConfig.java` (D-5), `M/web/JsonConfig.java` and `T/web/StrictJsonTest.java` (D-8) | Approve | Files stay unchanged (see 8.1) |
| 4 | Approve the new file `M/model/NoteSummary.java` (D-6) | Approve | Architect revises the list payload |
| 5 | Approve the file-by-file dispositions of section 6 (3 delete, 1 new, 1 keep, 47 overwrite), including that rewritten content may match existing content (C-2) | Approve | Any file the user excludes becomes "keep unchanged" and its task is adjusted |
| 6 | Note the behaviour changes (no choice needed unless stated) | see below | see below |

Behaviour changes for item 6 (C-3):

- **D-8**: loose JSON coercion. `{"title": 123}` is stored as the text "123" (still validated for blank and length). Becomes the case if the deletions in item 3 are approved.
- **D-9**: unsupported content type answers 415 (was 400).
- **D-16**: values made only of invisible format or control characters (for example U+200B, U+FEFF, U+0000) are rejected as blank. Narrows accepted input compared with the existing app. **Option (b) is available**: treat them as content, as today. Existing stored rows made only of such characters still list and view, but editing them needs valid input (R-2).
- **D-17**: the request fingerprint encoding changes. **R-12**: a create retried with a key issued by the old app (for example a browser tab open across the upgrade whose first attempt reached the server) gets 409 instead of a 200 replay. The UI keeps the values and the list shows the earlier note.
- D-15: integrity violations that escape validation show as 500, not 400. D-18: logging policy. D-19/C-4: no stage runs the app on `./data/notes-v2`; the user is advised to copy `data/notes-v2.mv.db` to a backup (done by the user, not an agent) before the first manual start.

If the user does not choose, the plan proceeds with the architecture defaults: D-4 (a), D-7 keep, deletions approved only if the user says so, D-16 (a).

## 9. Risks

| ID | Risk | Mitigation |
|---|---|---|
| R-P1 | The module does not compile between TASK-003 and TASK-005 (port change), so per-task test runs for those tasks wait until TASK-005 ends | Compile group stated in section 2. Tests of TASK-003..TASK-005 are executed together once the module compiles and results are recorded per task. Not a claim that they passed before they ran |
| R-P2 | Wholesale overwrite loses working behaviour or tests (architecture R-1) | Clean-tree and base-commit check (TASK-001); tests in the same task as the code (C-1 d); git history keeps old files; no destructive git operation; full suite at TASK-012 |
| R-P3 | `-DexcludedGroups=browser` or `-Dgroups=browser` is overridden by the pom Surefire configuration | Developer reports it. No pom edit without approval |
| R-P4 | Playwright download or missing Chrome/Edge gives partial browser evidence (R-5) | Evidence rules (D-13); skips recorded, never shown as passes |
| R-P5 | 409 browser scenario relies on `route.fetch()` followed by `route.abort()` (R-13, DR-019) | Real path first, labelled fallback, reason recorded (C-5) |
| R-P6 | Accidentally starting the app on real data or touching `data/notes-v2.mv.db` | C-4 rule in this plan; tests use `mem:` or `@TempDir`; `TestIsolationTest`; `data/` is gitignored |
| R-P7 | Create check order broken by a natural implementation (DR-001) | C-7 acceptance criteria in TASK-005; one test per check-order row; reviewer checks explicitly |
| R-P8 | Timing test flaky on a loaded machine (R-8) | Warm-up, fixed iterations, assert on the max against the REQ value, raw timings recorded; a failure is reported with numbers, not retried silently |
| R-P9 | Concurrency test hits an H2 lock timeout (R-6) | Bounded waits; a lock timeout is reported, not hidden |
| R-P10 | User decisions at Gate 2 (D-4 b, D-6, D-7 drop) force an architecture revision and a new design review pass | Design review has used 2 of 3 iterations. Revisions would use the third. Escalate if still unresolved |
| R-P11 | Existing notes in `./data/notes-v2` that fail the new validator (R-2) and the old-key replay case (R-12) | Accepted by architecture; surfaced at Gate 2 |
| R-P12 | DR-015 upstream wording inconsistency in `01-requirements.md` | Orchestrator may tidy the wording. Requirement content must not change |

## 10. Requirement-to-Task Traceability

| Requirement ID | Task IDs |
|---|---|
| REQ-001 | TASK-005, TASK-007, TASK-009, TASK-011 |
| REQ-002 | TASK-002, TASK-003, TASK-004, TASK-006, TASK-007 |
| REQ-003 | TASK-009, TASK-011 |
| REQ-004 | TASK-005, TASK-007, TASK-009, TASK-011 |
| REQ-005 | TASK-003, TASK-004, TASK-005, TASK-007, TASK-009, TASK-011 |
| REQ-006 | TASK-003, TASK-004, TASK-005, TASK-007 |
| REQ-007 | TASK-002, TASK-003, TASK-005, TASK-009 |
| REQ-008 | TASK-002, TASK-004, TASK-005, TASK-009, TASK-011 |
| REQ-009 | TASK-009, TASK-011 |
| REQ-010 | TASK-007, TASK-009, TASK-011 |
| REQ-011 | TASK-009, TASK-011 |
| REQ-012 | TASK-005, TASK-009, TASK-011 |
| REQ-013 | TASK-005, TASK-007, TASK-009, TASK-011 |
| REQ-014 | TASK-003, TASK-004, TASK-005, TASK-007 |
| REQ-015 | TASK-009, TASK-011 |
| REQ-016 | TASK-009, TASK-011 |
| REQ-017 | TASK-004, TASK-005, TASK-007, TASK-009, TASK-011 |
| REQ-018 | TASK-009, TASK-011 |
| REQ-019 | TASK-009, TASK-011 |
| REQ-020 | TASK-003, TASK-004, TASK-005, TASK-007, TASK-009, TASK-011 |
| REQ-021 | TASK-009, TASK-011 |
| REQ-022 | TASK-009, TASK-011 |
| REQ-023 | TASK-004, TASK-005, TASK-007, TASK-011 |
| REQ-024 | TASK-002, TASK-005, TASK-007 |
| REQ-025 | TASK-002, TASK-005, TASK-007 |
| REQ-026 | TASK-002, TASK-005, TASK-009, TASK-011 |
| REQ-027 | TASK-003, TASK-005, TASK-007 |
| REQ-028 | TASK-007, TASK-009, TASK-011 |
| REQ-029 | TASK-009, TASK-011 (qualitative review at code review, Q-012) |
| REQ-030 | TASK-008, TASK-012 |
| REQ-031 | TASK-005, TASK-006, TASK-007, TASK-010, TASK-011, TASK-012 |
| REQ-032 | TASK-001, TASK-002, TASK-007, TASK-012 (qualitative review at code review, Q-012) |
| REQ-033 | TASK-001, TASK-007, TASK-009, TASK-011 |
| REQ-034 | TASK-009, TASK-010, TASK-011, TASK-012 |
| BR-001, BR-002 | TASK-002 |
| BR-003 | TASK-009, TASK-011 |
| BR-004 | TASK-005, TASK-007 |
| CON-001, CON-004 (hardening, no REQ) | TASK-006, TASK-007 |
| CON-007, RB-Q4 (pom unchanged) | TASK-001, TASK-012 |

All 34 REQ IDs (REQ-001..REQ-034) are mapped to at least one task. TASK-006 is traced to CON-001 and the project security rules (retained control, D-7) and to REQ-031 and REQ-002 through the unchanged configuration; it adds no feature.

## 11. Human Approval

- Status: submitted
- User approval: pending (Gate 2: the user approves the design-reviewed architecture and this plan together; Gate 2 also covers the file dispositions in section 6 and the decisions in section 8.2)
- Approver: pending
- Approval date: pending
- Next agent after Gate 2: `developer`
- Base commit: `b254568af46af1e7fd131435be57d71a718e40a4`
