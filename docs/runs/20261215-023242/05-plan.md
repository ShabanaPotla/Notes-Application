---
run_id: "20261215-023242"
stage: implementation-planning
agent: implementation-planner
status: submitted
approval: pending (Gate 2 not given)
inputs:
  - docs/runs/20261215-023242/01-requirements.md (Gate 1 approved, section 14)
  - docs/runs/20261215-023242/03-architecture.md (iteration 2)
  - docs/runs/20261215-023242/04-design-review.md (approved at iteration 2, N-1..N-5)
  - repository structure (src/main, src/test, read only)
created: "2026-12-15"
---

# Implementation Plan: Notes Application (run 20261215-023242)

Status: **submitted, pending Gate 2.** Nothing is implemented. Gate checks: Gate 1 approved (requirements section 14); design review approved at iteration 2 (2 of 3 iterations used); architecture iteration 2 accepted by the reviewer. No application code, no `pom.xml` change, no Java release change, no new dependency anywhere in this plan.

## 1. Implementation overview

The run is an enhancement of the existing Spring Boot app (Q-001). Planned change groups:

| Group | Architecture ref | Requirements | Nature |
|---|---|---|---|
| G0 Baseline | - | all | Run the suite first, grep test impact |
| G1 Success messages | AD-03, M-5 | REQ-003, 015, 022 (REQ-029) | Static UI only plus guard test |
| G2 Title-only list | AD-04, M-6 | REQ-007 | Static UI only |
| G3 Verify-only coverage | AD-05, AD-06 | REQ-017, 019, 021, 023, Q-004 limits | Tests only |
| G4 Server-side idempotency (Option A) | AD-02, B-1, M-1..M-4, M-7, N-1..N-4 | REQ-005 (REQ-033, 031) | New table, header, 2 service types, 1 persistence operation. **Isolated in TASK-007..TASK-017 so it can be dropped as a block** |
| G5 Option B fallback | D-1 Option B | REQ-005 | Document residual gap; replaces G4 |
| G6 Optional decisions | D-3, D-4, D-5 | none (scope hygiene) | Conditional, default not executed |
| G7 Verification | - | all | `mvn test`, actual results recorded |

Existing guards and tests are extended, never loosened or deleted. Package rules (`PackageStructureTest`): service must not import web; web must not import persistence; persistence must not import web or service.

## 2. Gate 2 decisions (D-1..D-5)

The plan assumes the defaults below unless the user says otherwise at Gate 2.

| ID | Decision | Default used by this plan | Alternative | Effect on tasks |
|---|---|---|---|---|
| D-1 | REQ-005 approach | **Option A**: server-side `Idempotency-Key`, SHA-256 fingerprint, 409 on key reuse with different content (architect and reviewer recommendation) | Option B: keep client-only guard (`saving` flag, covered by S9), record residual gap as known limitation | A: execute TASK-007..TASK-017, skip TASK-018. B: skip TASK-007..TASK-017, execute TASK-018 |
| D-2 | List content | **Title-only** (Q-005 resolution) | Keep description preview (amends Q-005 resolution) | If alternative: skip TASK-004 and the title-only part of TASK-006 |
| D-3 | Remove unused `gson` | **Keep** (no pom change) | Remove (dependency change, needs explicit approval) | Only if chosen: execute TASK-021 |
| D-4 | Client-side search box | **Keep** | Remove (changes tested ENH-002 behaviour) | Only if chosen: execute TASK-020 |
| D-5 | Search matching with a title-only list | **Title and description** (current tested behaviour, documented as known behaviour) | Title only (changes `matchesNote` and tested behaviour) | Only if chosen: execute TASK-019; mutually exclusive with TASK-020 |

Dependency approvals needed by this plan: none (SHA-256 via JDK `MessageDigest`, `Clock` from `java.time`, `TransactionTemplate` from the existing JDBC starter).

## 3. Task breakdown

Legend: Complexity S/M/L (relative). Status "Active" = in the default plan; "Conditional" = only if the named decision selects it. All paths relative to the repo root; `src/main/java/org/example/notes` abbreviated as `main/…`, `src/test/java/org/example/notes` as `test/…`, `src/main/resources` as `res/…`.

### G0 Baseline

**TASK-001: Baseline test run and impact grep**
- Description: Before any change, run `mvn test` and record command, exit code, counts, failures, skipped checks (Edge expected skipped, REQ-034). Grep `src` for `.note-description`, `note-description`, `#alert`, `alert`, `matchesNote`, `#search` in tests, CSS, JS, HTML and list every test and style rule that the later UI tasks touch (M-6). Output goes into `06-implementation.md` by the developer, not into source.
- Requirements: REQ-030, REQ-031, REQ-034 (baseline evidence); supports REQ-007 impact analysis
- Files: none modified (read and run only)
- Dependencies: none
- Priority: P0. Complexity: S. Status: Active
- Acceptance: baseline results and impact list recorded with real output; failures at baseline are reported, not hidden, and escalated before further tasks.
- Testing: `mvn test` executed once on unmodified tree.

### G1 Success messages (AD-03)

**TASK-002: Add `#status` success region and wire create/update/delete**
- Description: Add a new element `#status` with `role="status"`, separate from `#alert` (stays `role="alert"`, errors only). Set text with `textContent`; clear on the next user action; no inline `style` attribute and no `<style>` block; wording at implementer discretion, clear and consistent (Q-007). `app.js` shows a message after a 2xx for create, update and delete, then reloads the list as today. Add CSS class rules in `style.css` only (no inline style).
- Requirements: REQ-003, REQ-015, REQ-022, REQ-029
- Files: `res/static/index.html`, `res/static/app.js`, `res/static/style.css`
- Dependencies: TASK-001
- Priority: P1. Complexity: S. Status: Active
- Acceptance: success text appears in `#status` after each of create, update, delete; `#alert` stays hidden and unchanged after success; errors still use `#alert`; message cleared on next action.
- Testing: covered by TASK-003 and TASK-006.

**TASK-003: Guard test for `#status`**
- Description: Add a new `StaticUiGuardTest` case: `#status` exists with `role="status"`, is a different element from the one with `role="alert"`, has no inline style. Existing guards (`errorAreaIsAnAlertRegion`, `noInlineStyleAttributesOrStyleBlocks`, `deleteAsksForConfirmation`) are not edited except to extend.
- Requirements: REQ-003, 015, 022, REQ-029
- Files: `test/StaticUiGuardTest.java`
- Dependencies: TASK-002
- Priority: P1. Complexity: S. Status: Active
- Acceptance: new test passes; all pre-existing guard tests unchanged and passing.
- Testing: `mvn test -Dtest=StaticUiGuardTest` then full run in TASK-022.

### G2 Title-only list (AD-04)

**TASK-004: Render list entries with title only**
- Description: Use the TASK-001 grep result. Remove the description element creation from `renderNotes` and the `.note-description` CSS rule (and any HTML reference) only after confirming no test or style depends on them. Description stays reachable through View (REQ-008) and Edit (REQ-012). `matchesNote` is not changed here (AD-07; D-5 default).
- Requirements: REQ-007, REQ-008, REQ-012 (must still hold)
- Files: `res/static/app.js`, `res/static/style.css`, `res/static/index.html` if referenced
- Dependencies: TASK-001
- Priority: P1. Complexity: S. Status: Active (skipped if D-2 keeps the description preview)
- Acceptance: list shows title per note and no description; detail view and edit form still show the description; search box behaviour unchanged.
- Testing: TASK-006.

### G3 Verify-only coverage (AD-05, AD-06)

**TASK-005: Close missing coverage for already-met requirements**
- Description: Using the TASK-001 inventory, add only tests that are absent: PUT of a nonexistent id gives 404 `ApiError` (API) and UI shows an error, resets the form and reloads (REQ-017); DELETE of a nonexistent id gives 404 (API) and UI error (REQ-023); boundary tests exactly 100 / 1000 characters accepted and 101 / 1001 rejected for title and description; dismissing the delete confirm sends no request and leaves the note (REQ-021). Do not duplicate tests that exist.
- Requirements: REQ-017, REQ-019, REQ-021, REQ-023, REQ-024..REQ-027, REQ-031
- Files: `test/NotesApiIntegrationTest.java`, `test/web/NoteControllerTest.java`, `test/web/NoteRequestValidationTest.java`, `test/browser/NotesUiBrowserTest.java` (only where the inventory shows a gap)
- Dependencies: TASK-001
- Priority: P2. Complexity: S. Status: Active
- Acceptance: every listed scenario has an executed passing test; no existing test weakened.
- Testing: the added tests themselves.

**TASK-006: Browser tests for success messages and title-only list**
- Description: In `NotesUiBrowserTest` add: success text in `#status` after create, update and delete while `#alert` remains hidden (existing assertion stays); list entries show titles and no description text (skip this half if D-2 alternative); description visible in view and edit; existing S9 double-click test untouched and still green. Playwright browsers per existing `BrowserMatrix` (Chromium, Firefox required; Edge optional, recorded as skipped if absent).
- Requirements: REQ-003, 007, 008, 012, 015, 022, 034
- Files: `test/browser/NotesUiBrowserTest.java`
- Dependencies: TASK-002, TASK-004
- Priority: P1. Complexity: M. Status: Active
- Acceptance: new tests pass in required browsers; skipped browsers recorded.
- Testing: `mvn test -Dtest=NotesUiBrowserTest`.

### G4 Option A: server-side idempotency (AD-02). Conditional on D-1 = A (default)

All of TASK-007..TASK-017 are dropped together if the user picks Option B. They add no change to the `note` table, to `Note`, or to any request/response body except the optional header and the 200/409 responses.

**TASK-007: Types, schema and Clock bean (N-2)**
- Description: (a) `schema.sql`: add `create_request(request_key VARCHAR(64) PRIMARY KEY, note_id BIGINT NOT NULL, request_fingerprint CHAR(64) NOT NULL, created_at TIMESTAMP NOT NULL, FOREIGN KEY (note_id) REFERENCES note(id) ON DELETE CASCADE)` with `CREATE TABLE IF NOT EXISTS` (additive, idempotent, existing `./data/notes-v2` upgrades in place). (b) New `service.CreateResult(Note note, boolean created)` and unchecked `service.IdempotencyConflictException`. (c) New persistence-level result type (for example a record holding the note, a created flag and the stored fingerprint) in package `persistence`, never `CreateResult` (persistence must not import service). (d) Add a `java.time.Clock` bean (Spring Boot does not provide one; system UTC) in an existing config location or a small new configuration class in an existing package; no new dependency.
- Requirements: REQ-005, REQ-032
- Files: `res/schema.sql`; new `main/service/CreateResult.java`, `main/service/IdempotencyConflictException.java`, new persistence result type under `main/persistence/`; config class holding the `Clock` bean
- Dependencies: TASK-001, decision D-1 = A
- Priority: P1. Complexity: M. Status: Conditional (D-1 A)
- Acceptance: app starts against an existing file DB and a fresh one; `PackageStructureTest` still passes; no pom change.
- Testing: `ContextLoadsTest`, `PackageStructureTest`, TASK-012.

**TASK-008: `insertIdempotent` in the persistence layer, with transaction design (N-1, M-2, M-3, M-4)**
- Description: Add to `NoteRepository` and implement in `JdbcNoteRepository`: `insertIdempotent(key, fingerprint, title, description)` returning the persistence result type (created-or-existing, with the stored fingerprint). Mechanism, stated explicitly (N-1): use a `TransactionTemplate` created from the existing `PlatformTransactionManager` (JDBC starter, no new dependency) inside `JdbcNoteRepository`. Transaction 1 inserts the note and the key row atomically (also purges rows older than 24 h with a bound timestamp parameter computed from the injected `Clock`). The `catch (DuplicateKeyException)` is outside `TransactionTemplate.execute`, so the failed transaction has already rolled back (note row included); then transaction 2 (a new `execute` call) re-reads the winning key row and its note. The comparison of fingerprints is done by the caller (service). A losing insert consumes an auto-increment id; gaps accepted. Keep the existing key-less `insert` (N-2) so current service and controller tests stay valid. Constructor of `JdbcNoteRepository` gains `Clock` and the transaction template or manager (N-2); update `JdbcNoteRepositoryTest` construction accordingly. A single `@Transactional` method that catches the exception itself is not allowed (the re-read would run in a rollback-only transaction).
- Requirements: REQ-005, REQ-033, REQ-031, REQ-032
- Files: `main/persistence/NoteRepository.java`, `main/persistence/JdbcNoteRepository.java`, `test/persistence/JdbcNoteRepositoryTest.java` (construction only here; new cases in TASK-012)
- Dependencies: TASK-007
- Priority: P1. Complexity: L. Status: Conditional (D-1 A)
- Acceptance: new key stores note and key row together; same key returns the original note and stored fingerprint without a second note; SQL fully parameterised; purge uses `Clock`, no `Thread.sleep` anywhere.
- Testing: TASK-012, TASK-015.

**TASK-009: Service `create` with key, key-less overload, fake repository (M-1, N-2, N-3)**
- Description: `NoteService.create(key, title, description)` returns `CreateResult`: computes `SHA-256(title + U+0000 + description)` as lowercase hex via JDK `MessageDigest`, calls `insertIdempotent`, maps persistence result to `CreateResult(note, created)`; same key with different fingerprint throws `IdempotencyConflictException` and stores nothing. Keep the existing key-less `create(title, description)` (no key means old plain-insert path, 201). Service has no transactions and no database types. Update `FakeNoteRepository` to implement `insertIdempotent` in memory so `NoteServiceTest` remains DB-free. N-3: a replay with equal content returns the note as currently stored (possibly edited since), still created=false; this is deliberate and covered by a test.
- Requirements: REQ-005, REQ-002, REQ-032
- Files: `main/service/NoteService.java`, `test/service/FakeNoteRepository.java`
- Dependencies: TASK-008
- Priority: P1. Complexity: M. Status: Conditional (D-1 A)
- Acceptance: existing `NoteServiceTest` cases pass unchanged; new behaviours per TASK-013.
- Testing: TASK-013.

**TASK-010: Controller header handling and exception mapping (M-7)**
- Description: `NoteController.create` reads optional `Idempotency-Key`. Absent: key-less path, 201. Present: must match `[A-Za-z0-9_-]{1,64}`; blank, over-long or badly formed gives 400 `ApiError` (blank is not treated as absent). Key is used only after body validation succeeded (invalid bodies cannot consume keys). `CreateResult.created()` true gives 201 plus `Location`; false gives 200 with the `Note`. `GlobalExceptionHandler`: 400 for malformed header; 409 `ApiError` for `IdempotencyConflictException` with a message saying the key was already used for different content and that the earlier attempt may already have been saved, so the user should check the list (N-4). Controller must not touch the repository; web must not import persistence.
- Requirements: REQ-005, REQ-031
- Files: `main/web/NoteController.java`, `main/web/GlobalExceptionHandler.java`
- Dependencies: TASK-009
- Priority: P1. Complexity: M. Status: Conditional (D-1 A)
- Acceptance: behaviour table in architecture section 7 holds exactly; requests without the header behave as today.
- Testing: TASK-014, TASK-015.

**TASK-011: UI per-submission key and 409 handling (B-1, N-4)**
- Description: `app.js` generates a key when a blank form is shown and again after each successful save, cancel or 409; sends it as `Idempotency-Key` on create only. Accepts any 2xx (200 or 201) as success. On 409: discard the key, keep the typed values (REQ-028), show an error in `#alert` that includes the "earlier attempt may already have been saved, check the list" wording, and let the next submit use a fresh key. Key generation uses a browser built-in only (no library). Update or delete requests carry no key. The existing `saving` guard stays.
- Requirements: REQ-005, REQ-028, REQ-033
- Files: `res/static/app.js` (and `index.html` only if a hidden element is needed; no inline style)
- Dependencies: TASK-010, TASK-002
- Priority: P1. Complexity: M. Status: Conditional (D-1 A)
- Acceptance: S9 still passes (one POST, one row); lost-response retry creates one note; edited resubmit after 409 succeeds with the edited content.
- Testing: TASK-016.

**TASK-012: Persistence tests for AD-02 (in-memory H2)**
- Description: Extend `JdbcNoteRepositoryTest`: atomic insert stores note and key together; failure of the key insert leaves no orphan note; concurrent same-key inserts (two threads, bounded wait, for example `Future.get` with timeout) yield exactly one note row and one key row; stored fingerprint returned on replay; purge removes only rows older than 24 h using a fixed or settable `Clock` (no sleeps); deleting the note cascades its key so the key can be reused (new note); same content under different keys creates two notes (Q-003).
- Requirements: REQ-005, REQ-033
- Files: `test/persistence/JdbcNoteRepositoryTest.java`
- Dependencies: TASK-008
- Priority: P1. Complexity: M. Status: Conditional (D-1 A)
- Acceptance: all cases deterministic and passing.
- Testing: `mvn test -Dtest=JdbcNoteRepositoryTest`.

**TASK-013: Service tests for AD-02 (fake repository, DB-free)**
- Description: Extend `NoteServiceTest`: replay returns same note with created=false; different keys create separate notes; same content with different keys allowed; same key with different content throws `IdempotencyConflictException` and stores nothing; no key uses the old path; replay after the note was edited returns the current stored note (N-3). Existing cases unchanged.
- Requirements: REQ-005
- Files: `test/service/NoteServiceTest.java`
- Dependencies: TASK-009
- Priority: P1. Complexity: S. Status: Conditional (D-1 A)
- Acceptance: passes without any database or Spring context.
- Testing: `mvn test -Dtest=NoteServiceTest`.

**TASK-014: Controller and API tests for the header**
- Description: Extend `NoteControllerTest` and `NotesApiIntegrationTest`: header absent (201), valid (201, then replay 200 with same body), blank (400), over 64 chars (400), bad characters (400), same key with different content (409 with `ApiError` shape and N-4 wording), invalid body with a key does not consume the key (a later valid request with that key gets 201). `GlobalExceptionHandlerTest` gains the 409 mapping case.
- Requirements: REQ-005, REQ-031, REQ-026
- Files: `test/web/NoteControllerTest.java`, `test/NotesApiIntegrationTest.java`, `test/web/GlobalExceptionHandlerTest.java`
- Dependencies: TASK-010
- Priority: P1. Complexity: M. Status: Conditional (D-1 A)
- Acceptance: all cases pass; existing tests unchanged.
- Testing: the added tests.

**TASK-015: File-database restart replay test**
- Description: In the style of `PersistenceRestartTest`, post a create with a key, restart the context on the same file DB, repeat the same request, assert the original note returned (200) and still one note row.
- Requirements: REQ-005, REQ-002
- Files: `test/PersistenceRestartTest.java`
- Dependencies: TASK-008, TASK-010
- Priority: P1. Complexity: S. Status: Conditional (D-1 A)
- Acceptance: passes using the test's temporary file DB; production `./data/notes-v2` never touched (see `TestIsolationTest`).
- Testing: `mvn test -Dtest=PersistenceRestartTest`.

**TASK-016: Browser tests for AD-02**
- Description: In `NotesUiBrowserTest`: simulated lost response then retry creates one note; edit after a failed attempt with changed content gets 409, key dropped, error mentions the earlier attempt, resubmit with the edited content succeeds; S9 unchanged.
- Requirements: REQ-005, REQ-028, REQ-034
- Files: `test/browser/NotesUiBrowserTest.java`
- Dependencies: TASK-011
- Priority: P1. Complexity: M. Status: Conditional (D-1 A)
- Acceptance: pass in required browsers; skipped browsers recorded.
- Testing: `mvn test -Dtest=NotesUiBrowserTest`.

**TASK-017: Optional performance check for the keyed create**
- Description: Add the create-with-key path to `PerformanceTest` only if it is a small change (design review I-2). Limit stays 2 seconds.
- Requirements: REQ-030
- Files: `test/PerformanceTest.java`
- Dependencies: TASK-010
- Priority: P3. Complexity: S. Status: Conditional (D-1 A, optional)
- Acceptance: passes under 2 s locally; skip the task if it would require restructuring the test.
- Testing: `mvn test -Dtest=PerformanceTest`.

### G5 Option B fallback. Conditional on D-1 = B

**TASK-018: Record the REQ-005 residual gap**
- Description: No code change. The existing client guard (`saving` flag) and `s9DoubleClickingSaveCreatesExactlyOneNote` remain the REQ-005 evidence. In `06-implementation.md` and later the PR package "Known Limitations", state that a retry after a lost response or a scripted API replay with the same request can create a duplicate (Q-003 "retry" half not met server-side). Confirm S9 passes in TASK-022. REQ-005 reported as Partial with user acceptance.
- Requirements: REQ-005
- Files: run artifacts only (`docs/runs/20261215-023242/06-implementation.md` by the developer)
- Dependencies: TASK-001
- Priority: P2. Complexity: S. Status: Conditional (D-1 B; replaces TASK-007..TASK-017)
- Acceptance: limitation documented; S9 result recorded from an actual run.
- Testing: S9 via TASK-022.

### G6 Optional Gate 2 decisions (default: not executed)

**TASK-019: Restrict search to title (D-5 alternative)**
- Description: Change `matchesNote` in `app.js` to title only; update the browser test that searches a description-only term (`enh002ClientSideFilteringAndClearRestoresListApiSeeded`) to match the new behaviour. This changes existing tested behaviour; only with explicit approval.
- Requirements: none (scope hygiene; relates to AD-04, AD-07)
- Files: `res/static/app.js`, `test/browser/NotesUiBrowserTest.java`
- Dependencies: TASK-004, TASK-006
- Priority: P3. Complexity: S. Status: Conditional (D-5 = title only); mutually exclusive with TASK-020

**TASK-020: Remove the client-side search box (D-4 alternative)**
- Description: Remove `#search`, `matchesNote`, related CSS and the two ENH-002 browser tests. Only with explicit approval, since tests are removed.
- Requirements: none
- Files: `res/static/index.html`, `res/static/app.js`, `res/static/style.css`, `test/browser/NotesUiBrowserTest.java`
- Dependencies: TASK-004, TASK-006
- Priority: P3. Complexity: S. Status: Conditional (D-4 = remove)

**TASK-021: Remove unused `gson` dependency (D-3 alternative)**
- Description: Remove the `com.google.code.gson:gson` entry from `pom.xml` after confirming by grep that nothing imports it. This is a dependency change.
- Requirements: REQ-032 (hygiene), CON-007
- Files: `pom.xml`
- Dependencies: TASK-001
- Priority: P3. Complexity: S. Status: **Blocked** until explicit human approval of D-3 (CLAUDE.md, `java-testing.md`); not executed by default

### G7 Verification

**TASK-022: Final verification (`mvn test`, actual results)**
- Description: Run the full suite (`mvn test`) after all active tasks. Record exact command, exit code, total/failed/skipped test counts, names of any failures, and skipped checks (Edge if absent). Map results to REQ-001..034 (including REQ-030 from `PerformanceTest` and REQ-034 from the browser matrix). Check S9 and every pre-existing guard test still pass unmodified in intent. Never state a test passed unless this run executed it. On failure, report, fix through the owning task, and re-run; escalate unresolved issues.
- Requirements: all, especially REQ-030, REQ-031, REQ-034
- Files: none modified (evidence to `08-verification.md` by the verifier)
- Dependencies: all active tasks (TASK-001..006, plus TASK-007..016 and optional 017 under Option A, or TASK-018 under Option B, plus any selected G6 task)
- Priority: P0. Complexity: M. Status: Active
- Acceptance: build exit code and results recorded verbatim; zero unexplained failures.
- Testing: `mvn test` (and no claim of Java 26 / Spring Boot 4.2.0 support beyond what the run shows, R-6).

## 4. Dependency order

```
TASK-001
 |- TASK-002 -> TASK-003
 |      \------------------------------\
 |- TASK-004 -----------> TASK-006 <----+(002,004)
 |- TASK-005
 |- TASK-018 (Option B only)
 |- TASK-021 (blocked, D-3)
 |- TASK-007 -> TASK-008 -> TASK-009 -> TASK-010 -> TASK-011 (+002) -> TASK-016
 |                 |           |           |  \-> TASK-017 (opt)
 |                 |           |           \-> TASK-014
 |                 |           \-> TASK-013
 |                 \-> TASK-012
 |                 \-> TASK-015 (also needs 010)
 TASK-004,006 -> TASK-019 | TASK-020 (D-5 / D-4 only, exclusive)
 all active -> TASK-022
```

## 5. Priority

| Priority | Tasks | Count |
|---|---|---|
| P0 | TASK-001, TASK-022 | 2 |
| P1 | TASK-002, 003, 004, 006, 007, 008, 009, 010, 011, 012, 013, 014, 015, 016 | 14 |
| P2 | TASK-005, TASK-018 | 2 |
| P3 | TASK-017, TASK-019, TASK-020, TASK-021 | 4 |
| Total | | 22 |

Active count by D-1 choice (defaults for D-2..D-5):
- Option A active set: TASK-001..016 and TASK-022 = 17 required, plus optional TASK-017 = 18.
- Option B active set: TASK-001..006, TASK-018, TASK-022 = 8.
- Never executed by default: TASK-019, 020, 021.

## 6. Blocked and conditional tasks

| Task | Marker | Reason / unblock condition |
|---|---|---|
| TASK-007..TASK-017 | Conditional on D-1 = A | Gate 2 decision; dropped as a block under Option B |
| TASK-018 | Conditional on D-1 = B | Replaces the block above |
| TASK-004 (and half of TASK-006) | Conditional on D-2 = title-only | Default executed |
| TASK-019 | Conditional on D-5 = title only | Default not executed; excludes TASK-020 |
| TASK-020 | Conditional on D-4 = remove | Default not executed; excludes TASK-019 |
| TASK-021 | **Blocked** | Dependency change; needs explicit human approval (D-3) |
| TASK-017 | Optional | Execute only if trivial |

All tasks are blocked until Gate 2 approval. Plan has no other blockers.

## 7. Testing plan

| Layer | Existing kept | Added (task) |
|---|---|---|
| Service (fake, DB-free) | `NoteServiceTest` | replay, conflict, no-key, N-3 (TASK-013) |
| Persistence (in-memory H2) | `JdbcNoteRepositoryTest` | atomicity, concurrency with bounded wait, fingerprint, purge with fixed Clock, cascade (TASK-012) |
| Persistence (file DB) | `PersistenceRestartTest` | replay after restart (TASK-015) |
| Controller/API | `NoteControllerTest`, `NotesApiIntegrationTest`, `GlobalExceptionHandlerTest`, `NoteRequestValidationTest` | header cases, 200/201/409, 404 and boundary gaps (TASK-014, TASK-005) |
| Static guards | `StaticUiGuardTest` | `#status` guard (TASK-003); no existing guard loosened |
| Browser | `NotesUiBrowserTest` incl. S9 | status messages, title-only list, lost-response retry, 409 flow, confirm dismiss (TASK-006, 005, 016) |
| Performance | `PerformanceTest` | optional keyed create (TASK-017) |
| Architecture | `PackageStructureTest`, `ContextLoadsTest`, `TestIsolationTest` | unchanged; must stay green |

Rules: deterministic tests only (fixed `Clock`, bounded waits, no sleeps for timing); no external dependencies in unit tests; extend, never loosen guard tests; results recorded only from executed commands (TASK-001 baseline, TASK-022 final).

## 8. Risks

| ID | Risk | Mitigation in plan |
|---|---|---|
| R-1 | Option A is the largest change | Isolated in TASK-007..017; Option B fallback TASK-018 |
| R-2 | Transaction mechanism wrong (catch inside failed transaction) | TASK-008 states `TransactionTemplate` with catch outside `execute` and re-read in a second `execute` (N-1) |
| R-3 | Constructor change of `JdbcNoteRepository` breaks tests; no `Clock` bean | TASK-007 adds the bean; TASK-008 updates `JdbcNoteRepositoryTest` construction; key-less overloads kept (N-2) |
| R-4 | Persistence importing service types breaks `PackageStructureTest` | Persistence-level result type in TASK-007 |
| R-5 | H2 concurrency timing flakiness | Bounded wait, assert row counts, no sleeps (TASK-012) |
| R-6 | UI changes break existing guards or browser tests | Separate `#status`; TASK-001 grep first; guards extended only |
| R-7 | Search shows matches on hidden description text (AD-04 x AD-07) | Default documented as known behaviour; D-5 / TASK-019 offered |
| R-8 | Baseline already failing or Java 26 / Boot 4.2.0 build issue | TASK-001 surfaces it before changes; escalate |
| R-9 | Edge not installed | Recorded as skipped (REQ-034) |
| R-10 | After 409 the user may have two notes | Inherent (N-4); message wording in TASK-010/011 |

## 9. Requirement-to-task traceability

| Requirement | Tasks |
|---|---|
| REQ-001, 002 (met) | TASK-001, 022 (REQ-002 also 009, 015 under A) |
| REQ-003, 015, 022 | TASK-002, 003, 006, 022 |
| REQ-004, 006, 008..014, 016, 018, 020 (met) | TASK-001, 022 (REQ-008, 012 also TASK-004, 006) |
| REQ-005 | A: TASK-007..016 (017 optional), 022. B: TASK-018, 022 |
| REQ-007 | TASK-004, 006, 022 |
| REQ-009, 010 (met) | TASK-001, 022 |
| REQ-017, 023 | TASK-005, 022 |
| REQ-019, 021 | TASK-005, 022 |
| REQ-024..027 | TASK-005 (boundaries), 022 |
| REQ-028 | TASK-011, 016 (A); TASK-022 |
| REQ-029 | TASK-002, 003 |
| REQ-030 | TASK-001, 017, 022 |
| REQ-031 | TASK-005, 008, 010, 014, 022 |
| REQ-032 | TASK-007..010 (layering), 021 (optional), 022 |
| REQ-033 | TASK-008, 011, 012 (A), 022 |
| REQ-034 | TASK-001, 006, 016, 022 |
| Architecture / review items | AD-02: 007..016; AD-03: 002, 003; AD-04: 004; AD-05: 005; AD-06: 005; AD-07: 019/020 (decision); B-1: 009, 010, 011, 014, 016; M-1: 007, 009, 010; M-2: 008, 009; M-3: 008, 012, 015; M-4: 008, 012; M-5: 002, 003; M-6: 001, 004; M-7: 010, 014; N-1: 008; N-2: 007, 008, 009; N-3: 009, 013; N-4: 010, 011, 016; N-5: no action |

Every REQ-001..034 maps to at least one task. REQ-010 and the other "met (code)" requirements are proven only by TASK-022 executed results.

## 10. Implementation sequence

1. TASK-001 baseline run and grep.
2. TASK-002, then TASK-003 (G1).
3. TASK-004 (G2), then TASK-006; TASK-005 in parallel.
4. If D-1 = A: TASK-007, TASK-008, TASK-009, then TASK-012 and TASK-013 (parallel), TASK-010, TASK-014, TASK-015, TASK-011, TASK-016, optional TASK-017.
5. If D-1 = B: TASK-018 instead of step 4.
6. Selected G6 tasks only if the user chose them (TASK-019 or TASK-020; TASK-021 only with approval).
7. TASK-022 final `mvn test` and recorded results.

Suggested commit grouping for later: G1+G2+G3, then G4 (or G5), then G6, with each commit referencing REQ and TASK IDs. No push and no PR before Gate 3.

## Approval

- Status: submitted, pending Gate 2
- Task count: 22 (2 P0, 14 P1, 2 P2, 4 P3)
- Blocked: TASK-021 (approval needed); all tasks until Gate 2
- Next agent after Gate 2: `developer`
