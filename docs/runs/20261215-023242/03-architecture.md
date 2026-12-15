---
run_id: "20261215-023242"
stage: architecture
agent: architect
status: submitted (iteration 2, responds to 04-design-review.md iteration 1)
approval: pending (Gate 2 not given)
inputs:
  - docs/runs/20261215-023242/01-requirements.md (Gate 1 approved, section 14 resolutions)
  - docs/runs/20261215-023242/02-analysis.md
  - docs/runs/20261215-023242/04-design-review.md (iteration 1, changes_requested)
  - pom.xml, src/main, src/test, root architecture.md (read only)
created: "2026-12-15"
---

# Architecture: Notes Application (run 20261215-023242)

Status: **submitted for design review. Not approved.** Approval happens at Gate 2, by the user. Root `architecture.md` (run 20261210-140013) is not edited; root documents are updated only at release (Q-008).

Gate 1 check: `state.json` records `gate1_requirements: approved_2026-12-15_defaults_for_Q-001_to_Q-010`; `01-requirements.md` section 14 records the approval. Gate 1 is passed.

## 0. Change log (iteration 2)

| Finding | Revision | Where |
|---|---|---|
| B-1 | Key reuse with different content is specified: a SHA-256 fingerprint of title and description is stored with the key; same key with different content returns 409; the UI drops the key and tells the user. Tests added | 5, 6, 7, 8, 10, 11, AD-02 |
| B-2 | Second-tab claim removed. AD-02 rationale restated (retry after a lost response, direct API replay). D-1 reframed as two options with costs and a recommendation | AD-02, 14.1, 17 |
| B-3 | AD-04/AD-07 interaction stated; search keeps matching title and description by default; new Gate 2 decision D-5 | AD-04, AD-07, 15, 17 |
| M-1 | `service.CreateResult(note, created)` carries replay vs created to the controller | 5, 6, 7 |
| M-2 | Atomic "insert note and key" is one persistence operation; `NoteService` stays transaction-free and `NoteServiceTest` DB-free; `TransactionTemplate` dropped; the separate store component is folded into `JdbcNoteRepository` | 4, 5, 6, 15 |
| M-3 | H2 details pinned: `DuplicateKeyException`, re-read after rollback in a new transaction, bounded-wait concurrency test, id gaps accepted, file-DB restart replay test | 10, 11 |
| M-4 | Purge uses an injectable `java.time.Clock` and a bound timestamp; tests use a fixed clock, no sleeps | 8, 11 |
| M-5 | Success message uses a new element `#status` with `role="status"`, separate from `#alert`; new guard test; existing guards not loosened; no inline style | AD-03, 11 |
| M-6 | AD-04 test impact corrected: list entries are found by `.note-title`; no known test reads `.note-description`; the plan must grep | 11, 15 |
| M-7 | Blank `Idempotency-Key` value is malformed (400), not absent; a key is recorded only after validation passes | 7, 10 |

## 1. Architecture overview

Q-001 resolved this run as an **enhancement of the existing Spring Boot application**. The architecture is therefore the existing one, kept as is, plus a small number of targeted changes that close the gaps found in section 14. No re-platforming, no new layer, no new dependency.

The application is a single-process, single-user, local web app. One Spring Boot JVM serves a static HTML/CSS/JS page and a JSON API under `/api/notes` on embedded Tomcat bound to `127.0.0.1`. Notes (id, title, description) live in an embedded H2 file database, accessed with Spring JDBC (CON-001..CON-006).

## 2. Architecture style

Layered monolith: Controller -> Service -> Repository, with a thin static frontend. Retained because it already satisfies REQ-032 (modular code, enforced by `PackageStructureTest`) and the problem is five operations on one table. No JPA, no Spring Security, no template engine, no actuator.

## 3. Technology stack (inspected in `pom.xml`, unchanged)

| Concern | Existing choice | Decision |
|---|---|---|
| Java | `maven.compiler.release` 26 | Keep (CON-007) |
| Framework | Spring Boot 4.2.0 (`spring-boot-starter-parent`) | Keep. PAR lists "Java backend" without a framework; the framework was approved in run 20261210-140013 (baseline CON-008). No change proposed |
| Web | `spring-boot-starter-webmvc` | Keep |
| Validation | `spring-boot-starter-validation` | Keep |
| Data access | `spring-boot-starter-jdbc` (`JdbcClient`) | Keep; also supplies the transaction support the persistence layer uses for AD-02 |
| Database | H2 2.5.252, runtime, file mode `./data/notes-v2` | Keep (Q-004: file-based persistent) |
| JSON | Jackson 3 (Boot default) | Keep |
| Frontend | Plain HTML/CSS/JS, `fetch`, no libraries | Keep (CON-007) |
| Tests | JUnit (Boot-managed), MockMvc, Mockito, AssertJ; Playwright 1.65.1 (test scope) | Keep |
| `com.google.code.gson:gson` 2.15.0 | Compile scope, unused (pom comment says removal candidate) | **Not touched.** Removal would be a dependency change needing human approval; listed as optional item D-3 |

**New dependencies required by this architecture: none.** Everything in section 14 uses the libraries above. If the planner or developer finds one is needed, it must be flagged and approved before use (CLAUDE.md, `java-testing.md`).

## 4. Component diagram (textual)

```
Browser (Chrome / Edge / Firefox)
   |  GET /, /app.js, /style.css                (static)
   |  JSON over HTTP  /api/notes ...            (POST carries Idempotency-Key, new, AD-02)
   v
[Embedded Tomcat 127.0.0.1:8080]
   v
LocalRequestFilter (Host/Origin check, security headers)            [unchanged]
   v
NoteController --(@Valid NoteRequest, optional Idempotency-Key)--> NoteService --> NoteRepository (interface)
      |                                                                |                 |
GlobalExceptionHandler <--- NoteNotFoundException                      |        JdbcNoteRepository (JdbcClient)
 (400 / 404 / 500, ApiError JSON)                                      |                 |
                                                                       |                 v
                                                                       |        H2 ./data/notes-v2
                                                                       |        tables: note, (new) create_request
                                                          (new) CreateResult / IdempotencyConflictException (service)
```

## 5. Component responsibilities

| Component (package `org.example.notes`) | Responsibility | Change in this run |
|---|---|---|
| `NotesApplication` | Boot entry point | none |
| `model.Note` | Record (id, title, description) | none |
| `web.NoteController` | HTTP mapping, `@Valid`, no business logic | `POST` reads the optional `Idempotency-Key` header, checks its format, passes it to the service; returns 201 when `CreateResult.created()` is true and 200 on replay (AD-02). No repository access |
| `web.NoteRequest` | Request body with `@NonBlankText` and `@Size` (100 / 1000) | none |
| `validation.NonBlankText` + validator | Unicode-aware non-blank check, null fails | none |
| `web.GlobalExceptionHandler`, `web.ApiError` | Single JSON error shape; 400, 404, 500; no stack traces to client | 400 for a malformed or blank `Idempotency-Key`; 409 for `IdempotencyConflictException` (same `ApiError` shape) |
| `web.LocalRequestFilter` | Loopback Host/Origin enforcement, CSP, nosniff, no-store | none (new header is same-origin; allowed) |
| `service.NoteService` | Use cases; throws `NoteNotFoundException`; no transactions, no database types | `create(key, title, description)` returns `service.CreateResult(Note note, boolean created)`, computes the fingerprint, throws `IdempotencyConflictException`; delegates the atomic work to the repository (AD-02) |
| (new) `service.CreateResult`, `service.IdempotencyConflictException` | Result record; unchecked exception | new |
| `service.NoteNotFoundException` | Unchecked, carries id | none |
| `persistence.NoteRepository` / `JdbcNoteRepository` | Parameterised SQL for the `note` and `create_request` tables | one new operation `insertIdempotent(key, fingerprint, title, description)` returning created-or-existing plus the stored fingerprint. It runs in one transaction (insert note, insert key row), catches `DuplicateKeyException`, rolls back, re-reads the winning row in a new transaction, and the caller compares fingerprints. Key purge uses an injected `java.time.Clock`. No separate store component |
| `schema.sql` | Idempotent DDL | add `create_request` table (AD-02) |
| `static/index.html`, `app.js`, `style.css` | Single-page UI | add `#status` element (`role="status"`), per-submission key with drop-on-409, title-only list (AD-03, AD-04, AD-02) |

## 6. Data flow

1. **Create.** The UI generates a key when a blank form is shown and again after each successful save, cancel or 409. It sends `POST /api/notes` with `Idempotency-Key`. Validation runs first (400, nothing stored, key not recorded). `NoteService` computes `fingerprint = SHA-256(title + U+0000 + description)` (JDK `MessageDigest`, no dependency) and calls `repository.insertIdempotent`. Outcomes: key new -> note and key row stored atomically -> `CreateResult(note, true)` -> 201. Key known and fingerprint equal -> `CreateResult(existing note, false)` -> 200. Key known and fingerprint different -> `IdempotencyConflictException` -> 409, nothing stored. If the header is absent the old path runs (plain insert, 201). The UI shows a success message and reloads on 2xx; on 409 it discards the key, keeps the typed values and shows an error asking the user to submit again.
2. **List.** `GET /api/notes` -> `[Note]` newest first; `[]` shows the empty-state message (REQ-009).
3. **View.** `GET /api/notes/{id}` -> 200 or 404; detail panel (REQ-008).
4. **Update.** `PUT /api/notes/{id}`: validation, then update; 0 rows -> 404 (REQ-017). UI shows success message and reloads; on 404 shows an error, resets the form and reloads.
5. **Delete.** UI asks `window.confirm`; cancel sends nothing (REQ-021). On confirm `DELETE`: 204 -> success message and reload; 404 -> error message and reload (REQ-023).
6. Precedence when several apply: 400 (body or header) before 404 or 409, because validation runs before the controller body.

## 7. API and integration design

| Method / path | Request | Success | Errors |
|---|---|---|---|
| `POST /api/notes` | `{"title","description"}`; optional header `Idempotency-Key` (new) | 201 `Note` + `Location`; **200** `Note` on a replay with the same content | 400; **409** same key with different content |
| `GET /api/notes` | none | 200 `[Note]` or `[]` | 500 only on fault |
| `GET /api/notes/{id}` | none | 200 `Note` | 400, 404 |
| `PUT /api/notes/{id}` | body as create | 200 `Note` | 400, 404 |
| `DELETE /api/notes/{id}` | none | 204 | 400, 404 |

The only API change is the optional header. A request without it behaves exactly as today, so existing clients and tests stay valid. `Idempotency-Key`: 1 to 64 characters from `[A-Za-z0-9_-]`. An absent header means no deduplication; a present but blank, over-long or badly formed value is 400 (it is not treated as absent). A key is recorded only after body validation succeeded, so invalid requests cannot consume keys. The 409 body uses the standard `ApiError` shape. No external integrations at runtime (Confluence and GitHub belong to the SDLC framework only).

## 8. Data storage design

- Existing: `note(id BIGINT AUTO_INCREMENT PK, title VARCHAR(100) NOT NULL, description VARCHAR(1000) NOT NULL)` with non-blank CHECKs. Unchanged; no timestamps on notes (Q-002).
- New: `create_request(request_key VARCHAR(64) PRIMARY KEY, note_id BIGINT NOT NULL, request_fingerprint CHAR(64) NOT NULL, created_at TIMESTAMP NOT NULL, FOREIGN KEY (note_id) REFERENCES note(id) ON DELETE CASCADE)`. Added with `CREATE TABLE IF NOT EXISTS`, so existing `./data/notes-v2` files upgrade in place on the next start with no data loss and no migration tool. `request_fingerprint` is the hex SHA-256 of title and description (B-1). Rows older than 24 hours are deleted when a new key is stored, using a bound timestamp computed from an injected `java.time.Clock` (bounded growth, testable without sleeps). `created_at` is on the key table only; notes stay without timestamps.
- Cascade means a replay of a key after its note was deleted creates a new note. That is a deliberate new submission, not a duplicate from a repeated request.

## 9. Security architecture

Scope per A-005 and CON-001/002: accidents and invalid input, plus standard local-app hygiene. Existing controls stay: loopback bind, Host/Origin filter, CSP, nosniff, no-store on API, no H2 console, no actuator, whitelabel error off, parameterised SQL only, `textContent` in the UI, no credentials anywhere. New surface: the `Idempotency-Key` header is length- and character-restricted before use and only passed as a bound SQL parameter. No new secrets, accounts or external calls.

## 10. Error handling

Every failure becomes `ApiError` JSON: 400 validation (field messages), 404 `NoteNotFoundException`, 400 for malformed JSON, wrong media type, bad id, and malformed or blank `Idempotency-Key`; 409 key reuse with different content; 500 generic with details logged only (REQ-031).

Concurrency and persistence rules for `insertIdempotent` (M-3):
- The primary key on `request_key` is the arbiter. Spring translates the H2 unique violation (error 23505) to `DuplicateKeyException`.
- The catch is outside the failed transaction: the insert transaction rolls back (note row included), then the winner is re-read in a new transaction, and the fingerprint comparison decides 200 or 409. A losing insert consumes an auto-increment id; gaps in ids are already accepted.
- A concurrent same-key insert may wait on H2's lock until the first transaction commits; tests use a bounded wait.
- Replay after an application restart works because keys are in the file database.

The UI keeps the user's input on any failure so it can be corrected (REQ-028).

## 11. Testing architecture

Existing suite is kept: service tests on `FakeNoteRepository` (DB-free; the fake gains the new operation), `JdbcNoteRepositoryTest` (in-memory H2 from `schema.sql`), MockMvc controller and validation tests, `NotesApiIntegrationTest`, `PersistenceRestartTest`, `PerformanceTest` (REQ-030), `StaticUiGuardTest`, Playwright browser tests (Chromium and Firefox required, Edge optional and recorded as skipped, REQ-034). Additions (to become plan tasks):

- Service (fake repository): replay returns the same note with `created=false`; different keys create separate notes; same content with different keys is allowed (Q-003); same key with different content throws `IdempotencyConflictException` and stores nothing (B-1); no key means the old path.
- Persistence (in-memory H2): atomic insert stores note and key together; failed key insert leaves no orphan note; concurrent same-key inserts yield exactly one note row and one key row, with a bounded wait; fingerprint stored and compared; purge removes only rows older than 24 h, using a fixed `Clock` (no sleeps); cascade after note delete lets the key be reused.
- Persistence on a file DB (`PersistenceRestartTest` style): a replay after a context restart returns the original note.
- Controller / API: header absent, valid, blank, over-length, bad characters (400); 201 vs 200; 409 body shape; invalid body does not consume the key.
- Browser: success message after create, update and delete in `#status`; double-click on Save still creates one note (existing S9 stays); a simulated lost response followed by a retry creates one note; edit after a failed attempt with changed content gets 409, the key is dropped and a resubmit succeeds with the edited content (B-1); list shows titles only; dismissing the confirm leaves the note.
- Guards: add a new `StaticUiGuardTest` case that `#status` exists with `role="status"` and is separate from the `#alert` `role="alert"` element, with no inline style. Existing guards (`errorAreaIsAnAlertRegion`, `noInlineStyleAttributesOrStyleBlocks`, `deleteAsksForConfirmation`) are not loosened. The existing browser assertion that `#alert` is hidden after success stays valid because success uses `#status`.
- AD-04 impact (M-6): list entries are located by `.note-title`; no test is known to read `.note-description`. The plan must grep tests and CSS before removing the description element and its style. The search tests stay valid (B-3, AD-07).

All tests deterministic, no external dependencies. Results must come from executed commands only.

## 12. Deployment considerations

Local only (CON-006): `mvn spring-boot:run` or the repackaged jar, started from the project root so `./data/notes-v2` resolves. The schema addition is additive and idempotent, so a rollback to the previous build leaves the extra table unused and harmless. No port, profile or config change.

## 13. Architectural decisions

| ID | Decision | Reason / alternatives |
|---|---|---|
| AD-01 | Keep the existing layered Spring Boot architecture; change only the gaps in section 14 | Q-001 enhancement; no new dependency; lowest regression risk |
| AD-02 | REQ-005 (Option A): client-generated `Idempotency-Key` per submission attempt, persisted in `create_request` with a content fingerprint, optional header; 201 on create, 200 on replay with equal content, 409 on the same key with different content | What it adds over the existing client guard is limited: (1) a retry after a lost response, which Q-003 names ("retry"); (2) a direct API replay with the same header. It does not cover a second tab: each tab has its own key, and Q-003 treats a second deliberate submission as allowed. The double-click half of REQ-005 is already met and tested (`s9DoubleClickingSaveCreatesExactlyOneNote`). Alternatives are in section 17 (D-1). The fingerprint and 409 stop a corrected edit being silently swallowed by an old key (B-1); this restores the earlier 409 behaviour (CHANGELOG) without content-based blocking. Rejected: in-memory map (lost on restart, no atomicity), blocking identical content (Q-003) |
| AD-03 | REQ-003, 015, 022: add a new element `#status` with `role="status"`, separate from `#alert` (which stays `role="alert"` for errors); text set with `textContent`, cleared on the next action, no inline style; wording at implementer discretion (Q-007) | UI-only. Reusing `#alert` would break existing tests and guards and announce success as an error |
| AD-04 | REQ-007: list entries show the title only; the description is shown through View and Edit (REQ-008, REQ-012) | Follows Q-005. Interaction with search: see AD-07 |
| AD-05 | REQ-017/023: keep HTTP 404 plus UI message, already implemented; add only missing test coverage | Q-006 resolution met by code; verify, do not rebuild |
| AD-06 | Length limits 100 / 1000 stay triple-enforced: UI `maxlength`, `@Size`, DDL | Q-004; already in place |
| AD-07 | Existing client-side note filter (search box, commit 5ef036c ENH-002) is left untouched. It matches title and description (`matchesNote` in `app.js`) | Q-002 excludes search from scope but it is existing, tested behaviour and violates no REQ. Interaction with AD-04: once the list is title-only, a query can match description text that is not shown in the list. Default: accept and document; the existing test that searches a description-only term stays valid. Restricting the filter to title would change tested behaviour and needs approval (D-5) |
| AD-08 | No change to Java release, pom.xml, dependencies or package structure | CLAUDE.md |

## 14. Gap analysis: existing application vs. approved requirements

Basis: reading `src/main` and the test file list; no tests were executed in this stage. "Met (code)" means the code path exists; the verifier must still prove it with executed tests.

### 14.1 Gaps that must change

| Req | Gap found | Change | Size |
|---|---|---|---|
| REQ-005 | `app.js` only has an in-flight `saving` flag (double-click is already met and tested, `s9`). No server-side protection against a retry after a lost response or a direct API replay; the `Idempotency-Key` mechanism was removed in the baseline rebuild | AD-02 (Option A) or accept the gap (Option B, D-1) | Medium |
| REQ-003, 015, 022 | UI shows no success message after create, update or delete (only a silent reload). `app.js` has an alert area for errors only | AD-03 | Small |
| REQ-007 | List renders title and description; resolution Q-005 says title only | AD-04 | Small |
| REQ-029 (supporting) | Without success feedback the UI is weaker on usability; fixed by AD-03 | AD-03 | n/a |

### 14.2 Already satisfied, verify only

| Req | Evidence in code | Remaining work |
|---|---|---|
| REQ-017 | `PUT` -> `repository.update` false -> `NoteNotFoundException` -> 404 `ApiError`; UI shows message, resets form, reloads | Confirm tests cover API and UI (browser test S7 covers delete elsewhere); add missing case if absent |
| REQ-023 | `DELETE` of absent id -> 404; UI shows message, reloads list | Same as above |
| Length limits (Q-004) | `NoteRequest` `@Size`, `maxlength` in HTML, DDL `VARCHAR(100/1000)` | Confirm boundary tests (exactly 100/1000 accepted, +1 rejected) |
| Confirmations (REQ-019, 021) | `window.confirm("Delete this note?")`; cancel returns before any request | Confirm browser test for dismiss |
| REQ-030 | `PerformanceTest` | Re-run and record |

### 14.3 Out-of-scope behaviour present in the baseline

Client-side search box (`#search`, `app.js`, `index.html`, browser tests). Not in any approved REQ. Decision item for Gate 2 (AD-07). No timestamps, paging or server-side search exist in HEAD (reverted in PR #5), consistent with Q-002.

## 15. Risks and trade-offs

| ID | Risk / trade-off | Mitigation |
|---|---|---|
| R-1 | AD-02 adds a table, a header, two service types and one repository operation: the largest change of the run | Additive DDL, optional header; the plan isolates it in its own tasks so it can be dropped if the user picks Option B |
| R-2 | Replay returns 200, not 201 | Documented; UI accepts any 2xx |
| R-3 | A key lost by a page reload means a new key and a possible duplicate | Accepted: Q-003 covers a repeated request, not a deliberate new submission |
| R-4 | AD-03/AD-04 touch `index.html`, `app.js`, `style.css` and `StaticUiGuardTest`; likely test impact is small (M-6) | Plan greps tests for `.note-description`; add guards, do not loosen any |
| R-5 | H2 duplicate-key behaviour under concurrency | Handled inside the persistence layer (section 10); bounded-wait concurrency test; service stays DB-free (M-2) |
| R-6 | Tests not run here; official Java 26 + Boot 4.2.0 support unconfirmed | Verifier records actual command output |
| R-7 | Unused `gson` dependency remains | Optional D-3; needs approval |
| R-8 | Search is outside the approved REQ set and, with AD-04, can match description text that is not displayed | AD-07 default: keep as is and document; D-5 offers title-only |
| R-9 | 409 adds a new error path the UI must handle | UI drops the key and keeps the input; browser test (section 11) |

## 16. Requirement traceability

| Req | Component(s) | Status | Action |
|---|---|---|---|
| REQ-001 | `index.html` form, `app.js`, `NoteController.create` | Met (code) | none |
| REQ-002 | `NoteService.create`, `JdbcNoteRepository.insert`, H2 file | Met (code) | none |
| REQ-003 | `app.js`, status area | **Gap** | AD-03 |
| REQ-004 | `app.js` `loadNotes` after save | Met (code) | none |
| REQ-005 | `NoteController`, `NoteService`, `CreateResult`, `JdbcNoteRepository.insertIdempotent`, `create_request`, `app.js` | **Partial** (double-click met; retry and API replay not) | AD-02 or D-1 Option B |
| REQ-006 | `NoteController.list`, `findAll` | Met (code) | none |
| REQ-007 | `app.js` `renderNotes` | **Partial** (shows description too) | AD-04 |
| REQ-008 | `GET /{id}`, detail panel | Met (code) | none |
| REQ-009 | `#empty-state` | Met (code) | none |
| REQ-010 | `loadNotes` after update and delete | Met (code) | none |
| REQ-011 | Edit button, `startEdit` | Met (code) | none |
| REQ-012 | `startEdit` pre-fills | Met (code) | none |
| REQ-013 | `PUT`, form | Met (code) | none |
| REQ-014 | `NoteService.update`, `JdbcNoteRepository.update` | Met (code) | none |
| REQ-015 | `app.js`, status area | **Gap** | AD-03 |
| REQ-016 | `loadNotes` after update | Met (code) | none |
| REQ-017 | `NoteNotFoundException`, `GlobalExceptionHandler`, `app.js` | Met (code) | verify tests (AD-05) |
| REQ-018 | Delete button | Met (code) | none |
| REQ-019 | `window.confirm` | Met (code) | verify test |
| REQ-020 | `DELETE`, `JdbcNoteRepository.delete`, reload | Met (code) | none |
| REQ-021 | Early return on cancel | Met (code) | verify test |
| REQ-022 | `app.js`, status area | **Gap** | AD-03 |
| REQ-023 | `DELETE` 404, `app.js` | Met (code) | verify tests (AD-05) |
| REQ-024 | `NonBlankText`, DDL CHECKs | Met (code) | none |
| REQ-025 | `NonBlankTextValidator` (whitespace and NBSP) | Met (code) | none |
| REQ-026 | `ApiError.fieldErrors`, `describeError` | Met (code) | none |
| REQ-027 | validation before service; update only after validation | Met (code) | none |
| REQ-028 | form values kept on failure | Met (code) | none |
| REQ-029 | whole UI | Met (qualitative), improved by AD-03 | review at code review |
| REQ-030 | `PerformanceTest` | Met (by test, to re-run) | verification |
| REQ-031 | `GlobalExceptionHandler`, `LocalRequestFilter` | Met (code) | verification |
| REQ-032 | layered packages, `PackageStructureTest` | Met | review; AD-02 must follow the layers |
| REQ-033 | confirm dialog; validation before update | Met (code) | none |
| REQ-034 | plain HTML/JS; Playwright matrix | Met (by tests, to re-run) | Edge skipped if absent |

Constraints: CON-001..CON-006 unchanged; CON-007 honoured (no pom, Java or dependency change). BR-001..BR-004 are enforced by `NonBlankText`, `@Size`, delete confirmation and validate-before-update.

## 17. Items needing a human decision (for Gate 2)

- **D-1: REQ-005 approach.**
  - Option A (recommended): server-side `Idempotency-Key` with fingerprint and 409 (AD-02). Cost: new table, header, `CreateResult`, one repository operation, 409 path in the UI, concurrency and restart tests; the largest change of the run. Benefit: fully honours the word "retry" in Q-003 (retry after a lost response, API replay).
  - Option B: keep the existing client-only guard (`saving` flag, already tested by S9) and record the residual gap as a known limitation. Cost: nothing to build. Risk: a retry after a lost response, or a scripted replay, can create a duplicate; low probability on a loopback single-user app.
  - Recommendation: A, because Q-003 names "retry" and the change is additive and isolated. B is reasonable if the user prefers the smallest change. A is not the only way to meet Q-003.
- D-2: Title-only list (AD-04, default) or keep the description preview (amends the Q-005 resolution).
- D-3: Optional removal of unused `gson` (dependency change, approval required). Default: leave.
- D-4: Keep or remove the client-side search box. Default: keep.
- D-5 (new): with a title-only list, should search match title only, or title and description (default, current tested behaviour)? Restricting it changes existing tested behaviour.
- Dependency approvals required by this architecture: none. SHA-256 uses the JDK.

