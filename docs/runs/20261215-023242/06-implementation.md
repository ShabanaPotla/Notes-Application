---
run_id: "20261215-023242"
stage: implementation
agent: developer
status: submitted for code review
inputs: 01-requirements.md, 03-architecture.md, 04-design-review.md, 05-plan.md (Gate 2 approved: D-1 = A, D-2 = title-only, D-3 = keep gson)
created: "2026-12-15"
---

# Implementation: Notes Application (run 20261215-023242)

Nothing committed, pushed or opened as a PR. Changes are uncommitted in the working tree. No change to `pom.xml`, Java release or dependencies. Confluence not touched.

## 1. Task status

| Task | Status | Notes |
|---|---|---|
| TASK-001 | Done | Baseline run and impact grep (section 3) |
| TASK-002 | Done | `#status` region, create/update/delete messages |
| TASK-003 | Done | New `StaticUiGuardTest` case; no existing guard edited |
| TASK-004 | Done | List renders title only; `.note-description` CSS removed |
| TASK-005 | Done | Only real gaps filled (section 4) |
| TASK-006 | Done | Browser tests for status messages and title-only list |
| TASK-007 | Done | Schema, `CreateResult`, `IdempotencyConflictException`, `IdempotentInsert`, `Clock` bean |
| TASK-008 | Done | `insertIdempotent` with `TransactionTemplate` (catch outside `execute`, re-read in a second transaction) |
| TASK-009 | Done | `NoteService.create(key, ...)`, SHA-256 fingerprint, key-less overload kept, `FakeNoteRepository` extended |
| TASK-010 | Done | Header handling, 200/201, 400 for bad key, 409 mapping |
| TASK-011 | Done | Per-submission key, 409 handling in `app.js` |
| TASK-012 | Done | Persistence tests |
| TASK-013 | Done | Service tests |
| TASK-014 | Done | Controller, handler and API tests |
| TASK-015 | Done | File-DB restart replay test |
| TASK-016 | Done | Browser tests: lost response retry, 409 flow |
| TASK-017 | Not done (optional) | Would need a header-capable `send` in `PerformanceTest`; skipped to avoid restructuring (design review I-2). Keyed create is covered functionally; REQ-030 timing still measured for the key-less create |
| TASK-018..021 | Not implemented | As instructed (018 is Option B; 019/020 pending D-4/D-5; 021 blocked D-3) |
| TASK-022 | Evidence recorded below; formal verification belongs to `verifier-release` | |

## 2. Files

New (main): `src/main/java/org/example/notes/ClockConfig.java`, `service/CreateResult.java`, `service/IdempotencyConflictException.java`, `persistence/IdempotentInsert.java`, `web/InvalidIdempotencyKeyException.java`.

Modified (main): `src/main/resources/schema.sql`, `static/index.html`, `static/app.js`, `static/style.css`, `persistence/NoteRepository.java`, `persistence/JdbcNoteRepository.java`, `service/NoteService.java`, `web/NoteController.java`, `web/GlobalExceptionHandler.java`.

Modified (tests): `StaticUiGuardTest`, `service/FakeNoteRepository`, `service/NoteServiceTest`, `persistence/JdbcNoteRepositoryTest`, `web/NoteControllerTest`, `web/GlobalExceptionHandlerTest`, `NotesApiIntegrationTest`, `PersistenceRestartTest`, `browser/NotesUiBrowserTest`.

## 3. TASK-001 baseline

Command: `mvn -B test` on the unmodified tree. Purpose: baseline evidence (REQ-030, 031, 034).
Result: exit code 0, `Tests run: 248, Failures: 0, Errors: 0, Skipped: 0`, BUILD SUCCESS. `NotesUiBrowserTest` ran 60 tests, none skipped (all four browser specs of `BrowserMatrix` ran; no Edge skip occurred).

Impact grep (src, excluding app.js): `.note-description` is referenced only in `style.css` (no test selects it). `#alert` is used by `NotesUiBrowserTest` (S1, S2, S3, S7, failed-delete tests) and `StaticUiGuardTest.errorAreaIsAnAlertRegion`; unchanged, success uses `#status`. `#search` is used by two ENH-002 browser tests and CSS; untouched. `matchesNote` is only in `app.js`; untouched.

Finding that differs from the architecture note M-6: two existing browser tests asserted the description text inside the list item (`s2CreateAValidNoteAndSeeItListed`, `s5EditChangesTheListedNote`). Under D-2 (title-only) those assertions are obsolete. See deviations.

## 4. Implementation summary and traceability

| Requirement | What changed | Evidence (tests) |
|---|---|---|
| REQ-003, 015, 022, 029 | `#status` (`role="status"`, no inline style) separate from `#alert`; messages "Note created.", "Note updated.", "Note deleted."; cleared on next action | `StaticUiGuardTest.successAreaIsAStatusRegionSeparateFromTheAlertRegion`; browser `createUpdateAndDeleteShowASuccessMessage...`, `aValidationErrorShowsInTheAlert...` |
| REQ-007, 008, 012 | List shows title only; View and Edit still show description | browser `listShowsTheTitleOnly...`; adjusted S2, S5 |
| REQ-005, 033 | Optional `Idempotency-Key` (`[A-Za-z0-9_-]{1,64}`), `create_request` table, SHA-256 fingerprint of title + NUL + description, 201 on create, 200 on replay, 409 on same key with different content, key recorded only after body validation, 24 h purge via injected `Clock`, FK cascade | `NoteServiceTest` (+9), `JdbcNoteRepositoryTest` (+8 incl. 4-thread race, purge with settable clock, cascade, atomic rollback), `NoteControllerTest` (+7), `GlobalExceptionHandlerTest` (+2), `NotesApiIntegrationTest` (+7), `PersistenceRestartTest` (+1), browser lost-response retry and 409 flow |
| REQ-017, 023 | Code already met; added UI tests for PUT 404 and DELETE 404 | browser `savingAnEditOfANoteDeletedElsewhere...`, `deletingANoteDeletedElsewhere...`. API 404, boundary (100/101, 1000/1001) and dismiss-confirm (S6) tests already existed, so none were duplicated |
| REQ-028 | Typed values kept on 409; key dropped | browser 409 flow |
| REQ-031, 032 | Single `ApiError` shape for 400/409; layering kept (`PackageStructureTest` passes: persistence result type is `persistence.IdempotentInsert`, not a service type) | `GlobalExceptionHandlerTest`, `PackageStructureTest` |

Design points as implemented: `JdbcNoteRepository` constructor now takes `(JdbcClient, PlatformTransactionManager, Clock)`; `ClockConfig` supplies `Clock.systemUTC()`. `DuplicateKeyException` is caught outside `TransactionTemplate.execute`, then a second transaction re-reads the winner; up to two attempts, then `IllegalStateException`. Key-less `insert` and `NoteService.create(title, description)` are kept, so no existing test needed changes for them. Replay returns the note as currently stored (N-3, tested). The 409 message says the earlier attempt may already have been saved and to check the list (N-4). UI key uses `crypto.randomUUID()` with a `getRandomValues` fallback; key is regenerated after success, cancel and 409, and kept after other failures so a retry reuses it.

## 5. Final test run (TASK-022 evidence)

Command: `mvn -B test` (after all active tasks; first post-change run had 5 failures, fixed, then rerun).
Exit code: 0. `Tests run: 311, Failures: 0, Errors: 0, Skipped: 0`. BUILD SUCCESS.

| Class | Tests |
|---|---|
| NotesUiBrowserTest | 88 (4 browsers x 22 scenarios; none skipped) |
| NoteRequestValidationTest | 38 |
| LocalRequestFilterTest | 28 |
| NoteControllerTest | 24 |
| JdbcNoteRepositoryTest | 24 |
| NotesApiIntegrationTest | 22 |
| NoteServiceTest | 21 |
| GlobalExceptionHandlerTest | 19 |
| StaticUiGuardTest | 11 |
| StrictJsonTest | 10 |
| PackageStructureTest | 6 |
| BrowserLaunchPolicyTest, BrowserLaunchTest, PersistenceRestartTest | 4 each |
| ContextLoadsTest | 3 |
| FilterRandomPortTest, TestIsolationTest | 2 each |
| PerformanceTest | 1 |

Failures seen in the first post-change run and their fixes (both test defects, not product defects): (a) `JdbcNoteRepositoryTest` compared a short fingerprint with a `CHAR(64)` column that pads; tests now use 64-character fingerprints (real SHA-256 hex is always 64). (b) The lost-response browser test called `assertNoBrowserErrors`, which flags the deliberately aborted request; that call was removed from that one test with a comment. The ERROR/stack-trace lines in the console are the pre-existing expected 500 test in `GlobalExceptionHandlerTest`.

Skipped checks: none skipped in this run. Edge/other-browser availability was not separately investigated; no skip was reported.

## 5a. TASK-020 (D-4 = remove search box) and final result

Added after the user decided D-4 = remove. D-5 not applicable (TASK-019 not run). The 311-test figure in section 5 is history; the final result is below.

Changes: `static/index.html` (label and `#search` input removed), `static/app.js` (`searchInput`, `searchQuery`, `normalize`, `matchesNote`, `getVisibleNotes` and the input listener removed; `loadNotes` renders `allNotes`), `static/style.css` (all search rules removed), `browser/NotesUiBrowserTest.java` (the two ENH-002 tests removed: 8 test executions, 4 browsers x 2). `normalize` was used only by search, so it was removed with it.

Final command: `mvn -B test`. Exit code: 0. `Tests run: 303, Failures: 0, Errors: 0, Skipped: 0`, BUILD SUCCESS. `NotesUiBrowserTest`: 80 (was 88). All other class counts unchanged from section 5 (StaticUiGuardTest 11, NoteServiceTest 21, JdbcNoteRepositoryTest 24, NotesApiIntegrationTest 22, NoteControllerTest 24, PersistenceRestartTest 4, PackageStructureTest 6).

### TASK-020 scope flags (left untouched, not expanded)

- Root `design-review.md` and root `architecture.md` still mention the search box (stale text); root documents are updated only at release (Q-008).
- Run artifacts `03-architecture.md` (AD-07, D-4, D-5, section 14.3), `04-design-review.md` and `05-plan.md` still describe the search box; they are historical.
- No guard test (`StaticUiGuardTest`, `PackageStructureTest`) referenced `#search`; none changed. No server-side search endpoint exists. No README references found in the search grep.
- Comments in `app.js` `renderNotes` ("not affected by client-side filtering") are now stale wording; left as is.
- Section 7 limitation about search matching hidden description text no longer applies.

## 6. Deviations and notes

1. Existing tests changed: `s2CreateAValidNoteAndSeeItListed` and `s5EditChangesTheListedNote` previously asserted description text in the list item; they now assert it is absent (`.not().containsText`). This follows approved D-2 and Q-005, not a loosening of a guard. Architecture M-6 had assumed no test depended on description in the list. Reviewer should confirm.
2. `ClockConfig` is a new class in the root package `org.example.notes` (plan allowed an existing location or a small new class).
3. Extra class `web/InvalidIdempotencyKeyException` (package-private) added for the 400 mapping with a specific message.
4. `JdbcNoteRepositoryTest` gained an `@AfterEach` cleanup because keyed tests run with `NOT_SUPPORTED` propagation and commit; existing tests are unchanged.
5. A present but blank `Idempotency-Key` header is 400; an absent header takes the key-less path (M-7).

## 7. Known limitations

- A key lost by page reload gives a new key and a possible duplicate (R-3, accepted).
- After a 409 the user may end up with two notes (N-4, inherent).
- Search box and its matching on title and description are unchanged (D-4, D-5 pending); with a title-only list, a query can match text not shown in the list.
- `gson` remains an unused dependency (D-3 keep).
- Performance test does not exercise the keyed create (TASK-017 skipped).
- Java 26 / Spring Boot 4.2.0 support claimed only as far as this run shows.

## 8. Remaining tasks

TASK-017 (optional, skipped). Pending decisions: D-4, D-5 (TASK-019/020 not started). TASK-021 blocked. Next: code review, then verification (`08-verification.md`).

Next agent: `code-reviewer`.
