---
run_id: "20261215-023242"
stage: code-review
agent: code-reviewer
iteration: 1 of 3
status: approved
inputs: 01-requirements.md, 03-architecture.md, 04-design-review.md, 05-plan.md, 06-implementation.md, working-tree diff
created: "2026-12-15"
---

# Code Review: run 20261215-023242 (iteration 1, final working tree incl. TASK-020)

Review status: **approved** (no blocking findings; 7 non-blocking). Earlier 07-code-review.md overwritten; this is the review of the final tree. Read-only review of the uncommitted diff. No builds or tests were run by me; the developer's "303 tests, 0 failures" (final, section 5a) in 06-implementation.md is not independently verified here and must be re-executed by `verifier-release`.

## 1. Summary

The change set implements Gate 2 decisions D-1=A (server-side `Idempotency-Key`), D-2=title-only list, D-3=keep gson, plus the `#status` success region and added coverage tests. The transaction and catch design is sound: the `DuplicateKeyException` is caught outside `TransactionTemplate.execute`, so the failed transaction has already rolled back (no orphan note), and the winner is re-read in a fresh transaction. HTTP semantics are correct and the key is validated only after body validation, so an invalid body cannot consume a key.

## 2. Files reviewed

Main: `ClockConfig`, `persistence/IdempotentInsert`, `NoteRepository`, `JdbcNoteRepository`, `service/CreateResult`, `IdempotencyConflictException`, `NoteService`, `web/InvalidIdempotencyKeyException`, `NoteController`, `GlobalExceptionHandler`, `schema.sql`, `static/app.js`, `index.html`, `style.css`. Tests: diffs and test names of `StaticUiGuardTest`, `NotesUiBrowserTest`, `JdbcNoteRepositoryTest`, `NoteControllerTest`, and the other modified tests by name and selected content. `pom.xml`: `git diff` empty, so unchanged; no new dependencies.

## 3. Checklist

| Area | Result |
|---|---|
| Correctness | Pass. 201 on create (and key-less), 200 on same-key same-content replay, 409 on same key with different fingerprint, 400 on malformed or blank key, 400 on invalid body (body wins over key). |
| Concurrency | Pass. Race resolved by PK violation, loser re-reads in a new transaction, bounded to two attempts. 4-thread test exists (execution not verified by me). |
| Security | Pass. Key pattern `[A-Za-z0-9_-]{1,64}` enforced server-side, all SQL parameterised, no secrets (only grep hit is a test string "secret internal detail" asserting non-leakage), `.env`/`.mcp.json` not touched. 409 message leaks nothing. |
| Error handling | Pass with notes F-2, F-5. |
| Test coverage | Good: service (+9), persistence (+8), controller (+7), handler (+2), API (+7), restart (+1), browser lost-response and 409 flows. |
| Clarity / DRY | Good. Small classes, layering preserved (persistence result type does not depend on service). |
| Dependency safety | Pass. `pom.xml` unchanged; Java release unchanged; `Clock`, `TransactionTemplate` come from existing Spring dependencies. |

## 4. Specific checks requested

- **Fingerprint handling:** SHA-256 over `title + NUL + description`, UTF-8, lowercase hex = 64 chars, matches `CHAR(64)` (no padding problem). Comparison done in the service, not SQL. Values hashed untrimmed, consistent with "stored untrimmed". See F-1.
- **Key lifecycle in `app.js`:** one key per create submission; reused after network or 5xx failure and after 400 (the server never stored the key for an invalid body); replaced after success, cancel, 404 reset and 409; PUT/DELETE carry no key; `saving` guard retained; any 2xx accepted. `crypto.randomUUID` with `getRandomValues` fallback (localhost is a secure context). Correct.
- **Edited browser tests (`s2CreateAValidNoteAndSeeItListed`, `s5EditChangesTheListedNote`):** the title assertions and all other assertions are intact; only the description-in-list assertion changed from `containsText` to `not().containsText`. This follows approved D-2/Q-005 and is covered by a new positive test (`listShowsTheTitleOnlyWhileViewAndEditShowTheDescription`, which also checks View and Edit still show the description). It is not a guard loosening. Accepted. `StaticUiGuardTest` has an added case only; no existing guard edited.
- **D-4/D-5 / TASK-020 (superseded: user decided D-4 = remove):** removal covers exactly the plan scope: `#search` input and label (index.html), `searchInput`, `searchQuery`, `normalize`, `matchesNote`, `getVisibleNotes`, the input listener (app.js), all search CSS (style.css), and the two ENH-002 browser tests (8 executions, 88 to 80). `loadNotes` now renders `allNotes`; `allNotes` is still used by `startEdit` and the empty state, so no dead state. No guard test referenced search; none changed; no server search endpoint existed. Nothing beyond the plan was removed. TASK-019 (D-5) and TASK-018/021 not implemented; pom.xml diff empty. Removed tests are an approved scope change, not a guard loosening. See F-7.
- **TASK-018..021:** not implemented (no Option B note, no search change, `pom.xml` and gson untouched). Correct.
- **Secrets:** none found.
- **Scope:** no change to the `note` table, `Note`, or bodies; schema is additive (`CREATE TABLE IF NOT EXISTS`).

## 5. Findings

No Critical, High or Medium findings. All below are non-blocking.

| ID | Severity | Location | Description | Impact | Recommended correction |
|---|---|---|---|---|---|
| F-1 | Low | `NoteService.fingerprint` | NUL separator is ambiguous if a title or description contains U+0000 (`"a\0b"+"c"` vs `"a"+"b\0c"` hash equal). `NoteRequest` does not forbid NUL. | A replay with a shifted NUL boundary would be treated as the same content instead of 409. Practically negligible (single user, same key). | Optional: length-prefix the title (e.g. `title.length() + ":" + title + description`) or hash each field separately. |
| F-2 | Informational | `NoteService.create(key,...)` | Blank key throws `IllegalArgumentException`, which the catch-all would map to 500. Unreachable through the controller (pattern check first). | None today. | Optional: leave as defensive guard; add a one-line unit test if not present. |
| F-3 | Low | `JdbcNoteRepository.purgeExpiredKeys` | Purge `DELETE ... WHERE created_at < ?` runs inside every keyed create, with no index on `created_at`. | Full scan of a small table (rows live 24 h, single user); no real impact. | Accept; note for future if volume grows. |
| F-4 | Informational | schema FK `ON DELETE CASCADE` | Deleting a note frees its key, so replaying that key after deletion creates a new note (201). Tested (`deletingTheNoteReleasesItsKeyForANewNote`) and consistent with the design. | Intended behaviour. | Mention in PR Known Limitations. |
| F-5 | Low | `insertIdempotent` final `IllegalStateException` | The "neither stored nor found" path (two lost races) has no test and maps to 500 via catch-all. | Extremely unlikely; acceptable error shape. | Optional: unit test with a stub or leave documented. |
| F-7 | Low | `app.js` renderNotes comment | Comment "not affected by client-side filtering" is stale after TASK-020. Root `architecture.md`/`design-review.md` also still mention search (updated at release per Q-008). | Documentation only. | Fix the comment; update root docs at release. |
| F-6 | Informational | TASK-017 | Optional performance check of keyed create skipped (REQ-030 timing still measured for key-less create). Plan marks it optional. | Residual gap in REQ-030 evidence for the new path. | Verifier may time one keyed create manually, or accept. |

## 6. Missing tests (minor)

- F-5 path (two failed attempts) and F-2 guard if not already covered.
- A test that a keyed create with a different key and identical content creates two notes exists at the repository level; confirm an API-level case exists (not a blocker).
- No keyed-create performance check (F-6).

## 7. Security concerns

None blocking. Input validated at the edge, parameterised SQL, key length bounded (64) so no unbounded storage per request, purge limits growth. The existing `LocalRequestFilter` is not affected by the new header.

## 8. Dependency concerns

None. `pom.xml` unchanged; no new dependencies. `gson` remains unused by decision D-3 (documented).

## 9. Traceability check

| Requirement | Code | Tests | Verdict |
|---|---|---|---|
| REQ-005, REQ-033 | repo, service, controller, handler, schema, app.js | service, repo (race, purge, cascade, rollback), controller, API, restart, browser | Covered |
| REQ-003, 015, 022, 029 | `#status`, `showStatus` | guard test, browser tests | Covered |
| REQ-007, 008, 012 | title-only list, CSS cleanup | browser tests incl. two adjusted | Covered |
| REQ-017, 023 | existing code | new UI 404 tests (API 404 already existed) | Covered |
| REQ-028 | typed values kept on 409 | browser 409 flow | Covered |
| REQ-031, 032 | single ApiError, layering | handler tests, `PackageStructureTest` | Covered |
| ENH-002 search | removed per D-4 decision | two tests removed per plan | Intentional removal |
| REQ-030 | unchanged | key-less perf test only | Partial (F-6) |

TASK-001..016 and 022 match the implementation record; TASK-017 skipped (optional); TASK-018..021 not implemented, as required.

## 10. Final recommendation

**approved.** No required fixes. Findings F-1, F-3, F-5 and F-7 are optional improvements and may be deferred. `verifier-release` must re-run `mvn -B test` itself and record its own output (the developer's results are claims, not evidence for this review), and should record F-4 and F-6 as known limitations.

Next agent: `verifier-release`.
