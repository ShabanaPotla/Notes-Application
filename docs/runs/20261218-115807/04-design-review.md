---
run_id: "20261218-115807"
stage: design-review
agent: design-reviewer
status: approved
inputs:
  - docs/runs/20261218-115807/01-requirements.md (status approved, Gate 1 passed 2026-12-18)
  - docs/runs/20261218-115807/03-architecture.md (status submitted, iteration 2; iteration 1 reviewed earlier)
  - pom.xml (read only; iteration 2: unmodified per git status)
  - src/main/** and src/test/** (read only, to check section 16 and behaviour claims)
  - src/main/resources/schema.sql, src/main/resources/application.properties, src/test/resources/application.properties (read only)
  - .gitignore (read only, iteration 1)
  - data/ (existence check only, file not opened)
iteration: 2
created: "2026-12-18"
revised: "2026-12-18"
---

# Design Review: Notes Application rebuild (run 20261218-115807)

Current status: **approved** (iteration 2 of 3), with conditions for the implementation planner. See section 9 (Iteration 2 Review). Sections 1-8 are the iteration-1 record. I kept them unchanged for traceability.

---

# Iteration 1 record (unchanged)

## 1. Review Summary

Iteration 1 of 3. I reviewed `03-architecture.md` (iteration 1, status `submitted`) against the Gate-1-approved `01-requirements.md`. I treated the section 13 approval line as authoritative: all defaults Q-004..Q-013 and RB-Q1..RB-Q6 are accepted.

Upstream check: `01-requirements.md` is `approved` and has stable IDs REQ-001..REQ-034, BR-001..004, CON-001..007 and A-001..007. Its sections 11 and 13 still contain leftover "still open" wording (DR-015). I did not rely on that wording.

The architecture is sound and fits a single-user local application. It covers all 34 requirements and keeps the stack and `pom.xml` unchanged. It keeps the H2 DDL byte-identical, so `./data/notes-v2` stays compatible. Its File Disposition table matches the repository exactly. I checked these claims against the source (DR-016).

I found no Critical or High issues. Three Medium findings must be fixed in the architecture before planning:
- DR-001: the order of request checks on create is not pinned down at the point where a natural implementation would break it.
- DR-002: the 409 UI path does not keep the user's typed values (REQ-028 gap).
- DR-003: the `LocalRequestFilter` (D-7) is traced to REQ-033, but A-005 explicitly excludes malicious actors from REQ-033.

DR-009 is a Medium condition for the implementation planner, not the architect. The Low and Informational findings are recommended but do not block. Verdict: **changes_requested**. Only narrow, document-level corrections are needed. The overall design does not need rework.

## 2. Requirement Coverage

| REQ ID | Status | Architecture evidence | Review note |
|---|---|---|---|
| REQ-001 | Covered | 5 (UI shell, NoteRequest), 6.2, 7 | |
| REQ-002 | Covered | 6.2, 8, D-3 | |
| REQ-003 | Covered | 6.2 steps 11-12 | Success only on 2xx |
| REQ-004 | Covered | 6.2 step 11, 6.1 | |
| REQ-005 | Covered | 6.2, 7, 8, D-4, D-5 | See DR-001, DR-002, DR-004, DR-006 |
| REQ-006 | Covered | 6.1, 7 | |
| REQ-007 | Covered | D-6, `NoteSummary`, `ORDER BY id DESC` | Title-only list as required by Q-002 and Q-005 |
| REQ-008 | Covered | 6.3, D-6 | |
| REQ-009 | Covered | 6.1 step 4 | Empty state only after a successful empty list. Good |
| REQ-010 | Covered | 6.3 step 3, 6.4 step 6, 6.5 step 4 | |
| REQ-011 | Covered | 5, 6.4 | |
| REQ-012 | Covered | 6.4 step 1 (fresh `GET /{id}`) | |
| REQ-013 | Covered | 6.4 | |
| REQ-014 | Covered | 6.4 step 5, 8 | |
| REQ-015 | Covered | 6.4 step 6 | |
| REQ-016 | Covered | 6.4 step 6 | |
| REQ-017 | Covered | 6.4 steps 1, 5, 8; 10 | 404 behaviour as defined by Q-009 |
| REQ-018 | Covered | 5, 6.5 | |
| REQ-019 | Covered | 6.5 step 1 | |
| REQ-020 | Covered | 6.5 step 3, cascade | |
| REQ-021 | Covered | 6.5 step 2 | |
| REQ-022 | Covered | 6.5 step 4 | |
| REQ-023 | Covered | 6.5 step 5 | |
| REQ-024 | Covered | 7, D-10 | |
| REQ-025 | Covered | 7, `NonBlankTextValidator` | See DR-007 (invisible characters) |
| REQ-026 | Covered | 7, `ApiError.fieldErrors`, D-11 | |
| REQ-027 | Covered | 7 (check order), 6.4 step 4 | See DR-001 |
| REQ-028 | Partially covered | 6.2 steps 12 and 14, 6.4 step 7 | The 409 path (6.2 step 13) does not say that typed values are kept. See DR-002 |
| REQ-029 | Covered (qualitative) | 5, D-11 | Qualitative review, as accepted in Q-012 |
| REQ-030 | Covered | 11 `PerformanceTest` | See DR-011 |
| REQ-031 | Covered | 6.6, 10 | |
| REQ-032 | Covered (qualitative) | 2, `PackageStructureTest` | |
| REQ-033 | Covered | 6.4, 6.5, D-10 | The trace to D-7 is not valid. See DR-003 |
| REQ-034 | Covered | D-13, 11 | See DR-012 |

Out-of-scope check: there are no timestamps in the UI, no search, no paging, and the list is title-only (Q-002). There is no authentication, sharing, attachments or cloud sync (CON-002..005). `create_request.created_at` is internal and never shown, so it is not a timestamp feature. I accept this.

Scope creep check:
- D-4 (mandatory `Idempotency-Key`) is a valid way to meet REQ-005 and Q-003. It is not scope creep (DR-004).
- D-7 (`LocalRequestFilter`) is not a new feature. It is a security control that already exists in the code. It is acceptable, but it must be traced correctly (DR-003).
- I found no other component without a requirement.

## 3. Review Checklist

| Area | Status | Comments |
|---|---|---|
| Requirement coverage | Pass with one gap | All 34 REQs are mapped (section 15). REQ-028 has a gap on the 409 path (DR-002). The D-7 trace is invalid (DR-003). |
| Correctness | Pass with findings | Layering, data flow and API semantics are consistent. The check order on create must be made robust (DR-001). Smaller edge cases: DR-006, DR-007, DR-014. |
| Security | Pass | Loopback binding, Host/Origin guard, parameterised SQL, `textContent`-only rendering, CSP, no secrets, H2 console off. `.gitignore` covers `/data/`, `*.mv.db`, `*.trace.db`, `.env` and `.mcp.json` (verified). Logging claim needs tightening (DR-008). |
| Maintainability | Pass | Clear layers with guard tests. DRY validation in one place (D-11). `ClockConfig` and `JsonConfig` are removed and nothing else depends on them (verified by grep). |
| Scalability | Pass | Fits a single-user local app. The list is title-only. PK lookups. The key table is bounded by the note table through the cascade (D-5). No bottleneck at this scale. |
| Reliability | Pass with findings | Error mapping is complete, not-found is explicit, startup fails fast, concurrent same-key inserts are handled (R-6). Data-safeguard detail: DR-010. |
| Testing | Pass with findings | Every layer can be tested in isolation (fake repository, MockMvc, `@JdbcTest`, in-memory H2, Playwright). Timing and concurrency tests need explicit determinism rules (DR-011). Browser evidence must be reported honestly (DR-012). |
| Dependencies | Pass | `pom.xml` is unchanged (verified: Boot parent 4.2.0, release 26, H2 2.5.252, gson 2.15.0 unused, Playwright 1.65.1). No new dependency. Keeping gson (D-12) follows RB-Q4. |

## 4. Findings

| Finding ID | Severity | Description | Evidence | Recommendation |
|---|---|---|---|---|
| DR-001 | Medium | **The create check order (body validation before the key check) is fragile.** Section 7 says body validation runs before the `Idempotency-Key` check, and REQ-027 relies on that order. D-4 makes the key mandatory. The obvious way to do that, `@RequestHeader(required = true)`, makes Spring resolve and reject the missing header while it resolves the arguments. Spring resolves arguments in declared order, and the existing controller declares the header first. So a request with a missing key and an invalid body would get a generic 400 "Bad request" from `MissingRequestHeaderException` through `handleExceptionInternal`, with no `fieldErrors`. That breaks the documented order and the `InvalidIdempotencyKeyException` message. | 03 section 7 ("Order of checks on POST"), 6.2 steps 4-5, D-4, section 10 row "Missing or invalid Idempotency-Key". Existing `NoteController.create` uses `required = false` and declares the header first | State explicitly in sections 5 and 7 that the header is bound with `required = false` and checked in the controller method body, after `@Valid @RequestBody` has resolved. The missing-key and bad-pattern cases both raise `InvalidIdempotencyKeyException`. Add a `NoteControllerTest` case to section 11: missing key plus invalid body gives 400 with `fieldErrors`. Add a second case: missing key plus valid body gives 400 with the key message and stores nothing. |
| DR-002 | Medium | **REQ-028 gap on the 409 path.** 6.2 step 13 issues a new key and refreshes the list on 409, but does not say whether the typed title and description are kept. The realistic trigger is a network failure (step 14 keeps the key) followed by the user editing the values and saving again, which gives the same key with different content and a 409. REQ-028 requires that rejected input stays editable and that a corrected submission succeeds. | 03 6.2 steps 13-14; REQ-028; REQ-005 | Specify that on 409 the form keeps the typed values, a new key is issued, and the list is refreshed. A following Save with the new key then succeeds. Add this scenario (network failure or forced 409, then resubmit) to `NotesUiBrowserTest` or `NotesApiIntegrationTest` in section 11. |
| DR-003 | Medium | **D-7 (`LocalRequestFilter`) is traced to REQ-033, but A-005 limits REQ-033 to "accidental or invalid operations by the local user, not malicious actors".** Cross-site requests and DNS rebinding come from malicious web pages. My view on scope: keeping the filter is acceptable. It already exists in the code. It adds no dependency. It serves CON-001 (local-only use) and the project rules (`.claude/rules/java-testing.md` "Validate external input", `.claude/rules/security.md`). So it is a security control, not a feature. But the trace is wrong, and the traceability rule needs a correct trace. | 03 section 5 row "Local request guard", section 9 row "Cross-site and DNS-rebinding writes", D-7, section 15 rows REQ-031 and REQ-033, R-10; 01 A-005 | Re-trace D-7 and the filter to CON-001 plus the project security rules, labelled "security hardening, no REQ". Remove REQ-033 from its justification, or keep it only with a note that it is outside A-005. Record in D-7 that the design reviewer confirms the filter is in scope as a retained security control, subject to Gate 2 approval. |
| DR-004 | Informational | **D-4 mandatory `Idempotency-Key`: confirmed as in scope.** It is the simplest way to make every create server-side duplicate-safe, as Q-003 requires. It removes the unkeyed path (`NoteService.create(title, description)` and `NoteRepository.insert` as port methods). The shipped UI already sends a key (verified in `static/app.js`). The only impact is on external API clients (R-7). | 03 D-4, R-7; 01 REQ-005, Q-003 | No architecture change. The user must confirm D-4 option (a) at Gate 2, as the architecture already flags. |
| DR-005 | Low | **`created_at` changes meaning.** Existing rows were written with `LocalDateTime.now(Clock.systemUTC())`, which is UTC. The rebuilt code writes `CURRENT_TIMESTAMP`, which uses the H2 session time zone and is `TIMESTAMP WITH TIME ZONE` converted to `TIMESTAMP`. The column will then hold mixed time zones. No logic reads it, so this is harmless today, but it is a latent trap. | 03 section 8, D-5; existing `JdbcNoteRepository` line 50 | Use `LOCALTIMESTAMP`, or state in section 8 that the value is local database time, informational only, and mixed with older UTC rows. |
| DR-006 | Low | **The fingerprint encoding is ambiguous.** SHA-256(title + U+0000 + description) collides when an input contains U+0000. JSON allows `\u0000`, and the validator does not reject it. For example, ("a\0b","c") and ("a","b\0c") give the same fingerprint. With the same key, a different payload would then be replayed as 200 instead of returning 409. This is contrived, but it is a correctness gap in REQ-005 conflict detection. | 03 section 5 (Note service row), 6.2 step 6 | Use an unambiguous encoding, for example a length prefix for each field (`len(title):title:description`), or hash a canonical JSON array. Add a unit test in `NoteServiceTest`. |
| DR-007 | Low | **Invisible and control characters count as non-blank.** `Character.isWhitespace` and `isSpaceChar` do not cover U+200B (zero-width space), U+FEFF, U+0000 or other control characters. A title made only of these passes validation and the DB `TRIM` check, but it looks empty. REQ-025 means "only whitespace". The design should decide whether these count as blank. | 03 section 7 validation rules, D-10; existing `NonBlankTextValidator`; 01 REQ-025, BR-002 | Either treat format characters (`Character.getType == FORMAT`) and ISO control characters as blank, or document explicitly that they count as content. Add the chosen cases to `NoteRequestValidationTest`. |
| DR-008 | Low | **The "no note contents logged" claim is not guaranteed.** The 500 handler logs the stack trace. H2 constraint and integrity exception messages often include the SQL statement and the offending values, which can include note text. The new mapping from `DataIntegrityViolationException` to 400 does not say whether it logs. | 03 section 9 row "Logging", section 10 rows "DB constraint violation" and "Unexpected exception" | State that `DataIntegrityViolationException` is logged only by class name or constraint name, without the message, or not logged at all. For 500, either accept and document that H2 messages may contain note text in local logs, or log a sanitised message. |
| DR-009 | Medium (planner condition) | **The file disposition is safe in principle, but it needs execution safeguards.** I checked the counts: 51 existing files, 3 deletes, 1 new, 1 kept, 47 overwrites. They match the repository exactly. The deletions have no remaining dependants: `Clock` is used only by `JdbcNoteRepository`, which is rewritten, and by `JdbcNoteRepositoryTest`, which is rewritten. `JsonConfig` is used by no other class. The risk is R-1: production code and the whole regression suite are replaced together. Rollback relies only on git history. | 03 section 16, R-1; 01 section 9a; git status at review time shows `src/` clean on branch `claude-project` | For the implementation planner, not the architecture: (a) record the base commit hash and require a clean `src/` before the first overwrite; (b) copy the section 16 table into `05-plan.md` file by file for Gate 2 approval; (c) only the three approved files may be deleted; no rename or move, and no destructive git operation; (d) deliver each component with its REQ-traced tests in the same task; (e) run the full non-browser suite before the browser suite at verification. |
| DR-010 | Low | **There is no explicit safeguard for the first start of the rebuilt app on the real user data.** The DDL is identical and uses `IF NOT EXISTS`, so the risk is low. But section 9a calls `./data/notes-v2` user data, and the design has no step that stops a stage from starting the app against it unprompted, or that offers a backup. | 03 sections 8 and 12; 01 section 9a | State in section 12 that no pipeline stage starts the app against `./data/notes-v2` without user approval; verification uses tests with in-memory or `@TempDir` databases only. Optionally recommend that the user copy `data/notes-v2.mv.db` before the first manual start (the user does this, not the agent). |
| DR-011 | Low | **Timing and concurrency tests must stay deterministic (CLAUDE.md).** `PerformanceTest` uses wall-clock thresholds, and `JdbcNoteRepositoryTest` uses a two-thread latch. The assertions are deterministic, but the timing can be flaky on a loaded machine. | 03 section 11 rows `PerformanceTest` and `JdbcNoteRepositoryTest`; R-6, R-8 | Specify a warm-up, a fixed number of iterations, and assertion on the maximum (or a percentile) per operation, with raw timings recorded. For the concurrency test, specify a bounded await with a timeout and an assertion on the final row count only, not on which thread won. |
| DR-012 | Low | **Browser evidence wording.** D-13 says "Chromium stands in for Chrome and Edge when their channels are absent". Q-010 requires latest Chrome, Edge and Firefox, with any browser not executed recorded as skipped. Chromium results must not be reported as Chrome or Edge evidence. | 03 D-13, section 11 browser matrix; 01 Q-010, REQ-034 | Reword D-13: Chromium is extra evidence only; Chrome and Edge count as covered only when their own channel ran, otherwise they are reported as skipped. |
| DR-013 | Informational | **D-8 drops existing, tested hardening.** `JsonConfig` currently rejects numbers and booleans as text (a decision from an earlier run, cited in its Javadoc). After D-8, `{"title": 123}` is stored as "123". No source page requires strict coercion, so this is acceptable. It is still a visible behaviour change. | 03 D-8, D-9; existing `JsonConfig.java` | No change required. The user approves the deletion of `JsonConfig.java` and `StrictJsonTest.java` at Gate 2, as already flagged. |
| DR-014 | Low | **The `DataIntegrityViolationException` to 400 mapping is broad.** `DuplicateKeyException` and foreign-key violations are subclasses. An unexpected integrity bug, for example a duplicate escaping the repository, would show up as 400 "Validation failed" and not as a 500. That hides defects. The existing app does not have this mapping; it is new. | 03 section 10 row "DB constraint violation (backstop)" | Limit the 400 mapping to CHECK or NOT NULL violations, or keep integrity violations as 500 ("should not occur"). Either way, test it in `GlobalExceptionHandlerTest`. |
| DR-015 | Informational | **Upstream wording inconsistency.** `01-requirements.md` sections 11 and 13 ("Still open", "not addressed") and `state.json` notes contradict the approval line. I agree with the architect that the section 13 approval line is authoritative. | 01 sections 11 and 13; 03 section 0, R-11 | The orchestrator may tidy the wording. Requirement content must not change. No architect action. |
| DR-016 | Informational | **Claims verified (positive).** (1) There are 51 files under `src/` (19 main Java, 6 main resources, 25 test Java, 1 test resource); they match section 16 row by row. (2) The `schema.sql` DDL statements match section 8. Only the comment on line 9 mentions the purge. (3) `application.properties` values match section 5, including `jdbc:h2:file:./data/notes-v2` and `notes.allowed-hosts`. (4) `pom.xml` matches section 3. (5) `data/notes-v2.mv.db` exists and is gitignored. (6) The test properties shadow the main file with `jdbc:h2:mem:${random.uuid}`. | Repository inspection, read only | None. |
| DR-017 | Informational | **The rebuild may converge with the existing code.** Several rows say "likely identical content". Under the accepted RB-Q1 default, that is legitimate and not a defect. | 03 section 16 row 1 and others | The planner should state that matching content is acceptable when it is written against the REQ IDs and traced. This avoids pointless churn. |

## 5. Risks

- R-1 (rebuild regression) remains the main delivery risk. DR-009 lists the mitigations for the planner.
- Data risk to `./data/notes-v2` is low, because the DDL is identical and uses `IF NOT EXISTS`. DR-010 adds an explicit stage rule.
- R-5 and DR-012: browser evidence may be partial. It must be reported as skipped, never as passed.
- R-6: an H2 lock timeout during a concurrent same-key insert would surface as a 500 (`CannotAcquireLockException`). This is acceptable for a single user because Save is disabled while a request is in flight. It must be reported if observed.
- DR-007 and DR-006: edge-case input could create a visually empty note, or a replay could be wrongly accepted. The likelihood is low.
- Behaviour changes that need user awareness at Gate 2: mandatory key (D-4), deletion of `ClockConfig`, `JsonConfig` and `StrictJsonTest` (D-5, D-8), 415 instead of 400 (D-9), and loose JSON coercion (DR-013).

## 6. Required Changes

The architect must change these before planning (iteration 2):

1. **DR-001:** Pin the create check order. Bind the header with `required = false` and check it in the controller body after `@Valid @RequestBody`; a missing or invalid key gives `InvalidIdempotencyKeyException`. Add the two `NoteControllerTest` cases to section 11.
2. **DR-002:** In 6.2 step 13 (and section 10), keep the typed values on 409, issue a new key and refresh the list. Add a test scenario to section 11.
3. **DR-003:** Re-trace D-7 and `LocalRequestFilter` to CON-001 and the project security rules as security hardening. Correct sections 5, 9 and 15 and D-7. Record the reviewer's scope confirmation.

Recommended. The architect either addresses each item or records why it is accepted:

- DR-005, DR-006, DR-007, DR-008, DR-010, DR-011, DR-012, DR-014.

For the implementation planner, not the architect: DR-009 and DR-017.

## 7. Agreed Decisions

I agree with these decisions as written. Some need user confirmation at Gate 2, where noted.

- D-1 layered monolith; D-2 rewrite in place; D-3 unchanged DDL and reuse of `./data/notes-v2`.
- D-4 mandatory key (user confirmation at Gate 2; DR-004).
- D-5 no purge and deletion of `ClockConfig` (Gate 2 approval of the deletion; see DR-005).
- D-6 `NoteSummary` and fetch-on-edit (new file at Gate 2).
- D-7 keep `LocalRequestFilter`: in scope as a security control, once it is re-traced (DR-003).
- D-8 drop strict coercion (Gate 2 approval of the deletions; DR-013).
- D-9 standard 415; D-10 validation at the boundary, values stored untrimmed (Q-011); D-11 server-driven field messages.
- D-12 `pom.xml` unchanged; D-13 browser matrix, once reworded (DR-012); D-14 `JdbcClient` without an ORM.

## 8. Final Recommendation

- Status: changes_requested
- Iteration: 1 of 3
- Unresolved critical findings: 0 (Critical: 0, High: 0, Medium: 4, Low: 8, Informational: 5)
- Blocking for planning: DR-001, DR-002, DR-003. These are architect corrections, and all are narrow and document-level.
- DR-009 is a condition on `05-plan.md`. It does not block architecture approval.
- Next agent: `architect` (iteration 2). After that, re-review by `design-reviewer`.

---

# Iteration 2 review (current)

## 9. Iteration 2 Review

### 9.1 Review Summary

Iteration 2 of 3. I re-reviewed `03-architecture.md` iteration 2 (status `submitted`; section 17 maps DR-001..DR-017 to resolutions) against the approved `01-requirements.md` and my iteration-1 findings.

The three blocking Medium findings are resolved:
- DR-001: the create check order now holds by construction. The header binding is framework-optional and the key is checked explicitly in the method body. There is an 8-row deterministic response table and one test per row.
- DR-002: on 409 the UI keeps the typed values, issues a new key and refreshes the list. The API test and the browser test cover this path.
- DR-003: `LocalRequestFilter` is re-traced to CON-001 and the project security rules and labelled "security hardening, no REQ".

All recommended Low findings (DR-005..DR-008, DR-010..DR-012, DR-014) are fixed. The architect introduced new decisions D-15..D-19 and new risks R-12 and R-13 for them. I checked each decision and risk. They are sound and introduce no new scope, no new dependency and no `pom.xml` change.

The File Disposition is unchanged: 51 existing files, 3 deletes, 1 new, 1 keep, 47 overwrites. I re-verified this against the repository. No new file, move or rename is added.

Three new findings (DR-018..DR-020) are Informational and become planner or developer conditions. None of them blocks approval.

Verdict: **approved**. The conditions for `05-plan.md` are in section 9.7. "Approved with conditions" is not a schema status, so the status is `approved` and the conditions are listed explicitly. Architecture approval by the user still happens at Gate 2, together with the plan.

### 9.2 Upstream and scope check

| Check | Result | Evidence |
|---|---|---|
| `01-requirements.md` status | `approved` (Gate 1). No content change since iteration 1 | Front matter; REQ table unchanged |
| `03-architecture.md` status | `submitted`, iteration 2, schema sections present (0-17) | Front matter, section 17 |
| New scope or features | None. D-16 narrows accepted input as an interpretation of REQ-025. It is flagged at Gate 2 with option (b) | 03 D-16, 17.3 item 6 |
| New files | None. The counts in 16.3 are unchanged, and no row was added | 03 section 16 intro, 16.3 |
| New dependencies or `pom.xml` change | None. `OutputCaptureExtension` comes from the existing `spring-boot-starter-webmvc-test`. `pom.xml` was unmodified in the git status at session start | 03 section 3 ("needs approval: none"), 11 |
| DDL change | None. The DDL statements are byte-identical and only comments change | 03 section 8, 16 row 22 |
| Repository state | `src/` still has 51 files, as in iteration 1 (19 main Java, 6 main resources, 25 test Java, 1 test resource) | Glob of `src/**`, read only |

### 9.3 Requirement Coverage (iteration 2)

All 34 requirements are **covered**. Changes compared with iteration 1:

| REQ ID | Iteration 1 | Iteration 2 | Evidence |
|---|---|---|---|
| REQ-005 | Covered (with findings) | Covered | 6.2 steps 4-10, 7 "Create check order", D-4, D-17; tests NoteControllerTest (a)..(f), NoteServiceTest fingerprint, NotesApiIntegrationTest |
| REQ-025 | Covered (with DR-007) | Covered | 7 "Validation rules", D-16; NoteRequestValidationTest invisible-only cases. Residual limitation: DR-018 |
| REQ-027 | Covered (with DR-001) | Covered | 7 rows 3-5: validation wins over any key state; PUT order stated |
| REQ-028 | Partially covered | **Covered** | 6.2 steps 12-15, 10 (409 row), 15; NotesApiIntegrationTest (K+A 201, K+B 409, new key+B 201), NotesUiBrowserTest 409 recovery |
| REQ-031 | Covered | Covered | D-15 (integrity violations give 500, not disguised as 400), D-18 logging; GlobalExceptionHandlerTest |
| REQ-033 | Covered (invalid D-7 trace) | Covered, trace corrected | 15 row REQ-033 limited to A-005 scope; filter in separate "security hardening (no REQ)" row |
| REQ-034 | Covered (with DR-012) | Covered | 11.3 evidence rules, D-13, BrowserLaunchPolicyTest |

All other REQ IDs are unchanged from section 2 and remain covered. The out-of-scope check is unchanged: no timestamps in the UI, no search, no paging, no authentication. `created_at` stays internal and is never shown.

### 9.4 Review Checklist (iteration 2)

| Area | Status | Comments |
|---|---|---|
| Requirement coverage | Pass | All 34 REQs are covered. The REQ-028 gap is closed. The D-7 trace is corrected. Each hardening and security-rule item has its own non-REQ trace row in section 15. |
| Correctness | Pass | The create check order is deterministic (7, rows 1-8). I verified the rationale for "no `@Validated`, no parameter constraints": the existing `GlobalExceptionHandler` maps `HandlerMethodValidationException` to 400 with empty `fieldErrors`, so method validation would indeed lose the field messages. The fingerprint is injective (D-17). `created_at` is UTC again (D-5). Minor residual limitation: DR-018. |
| Security | Pass | D-18 logging policy. Database exceptions are logged without message or stack trace, which removes the realistic path for note text into logs. D-19 adds the real-data safeguard. The filter is retained as hardening. I verified that the existing filter already sets `Cache-Control: no-store` (`LocalRequestFilter` line 54), so this is not new behaviour. Wording nit: DR-020. |
| Maintainability | Pass | D-15 removes a custom mapping instead of adding vendor error-code parsing. D-16 is a small change in one validator. No new classes. |
| Scalability | Pass | Unchanged from iteration 1. |
| Reliability | Pass | Defects in integrity handling are now visible as 500 (D-15). Every UI outcome keeps the values (400/409/5xx/network). Key handling per outcome is consistent: 2xx and 409 issue a new key; 400, 5xx and network failure keep it. I traced the lost-response, edit, 409 and resubmit sequence and it ends in a defined state. |
| Testing | Pass | Determinism rules in 11.1: bounded awaits, scheduling-independent concurrency assertions, warm-up plus fixed iterations with an assertion on the maximum against the REQ value, bracketing for time values, sentinel-based log assertions. Each check-order row has a test. Browser 409 path and fallback: DR-019. |
| Dependencies | Pass | No change. `OutputCaptureExtension` and Playwright `Route.fetch()` are in existing dependencies. |

### 9.5 Per-finding status (iteration 1 findings)

| Finding ID | Severity | Iteration 2 status | Verification note |
|---|---|---|---|
| DR-001 | Medium | **resolved** | Sections 5, 6.2 steps 4-5 and 7 bind the header as `@RequestHeader(required = false)`. Validation comes from `@Valid @RequestBody` alone, with no parameter constraints and no `@Validated`. The key is checked in the first statement. The response table has 8 rows, and NoteControllerTest cases (a)..(f) use `verifyNoInteractions(service)`. NotesApiIntegrationTest checks that a missing key with a valid body stores nothing. Correct for Spring MVC argument resolution, independent of parameter order |
| DR-002 | Medium | **resolved** | On 409 (6.2 step 13) the typed values are kept, a new key is issued, the list is refreshed and the next Save gives 201. Section 10 row and section 15 REQ-028 are updated. There is a real-409 API test and a browser scenario (see DR-019) |
| DR-003 | Medium | **resolved** | Sections 4, 5, 9, 10, 15 and D-7 trace the filter to CON-001 and `.claude/rules/security.md` / `java-testing.md` as "security hardening, no REQ". REQ-031 and REQ-033 no longer cite it, and A-005 is quoted. My scope confirmation is recorded in D-7, subject to Gate 2 |
| DR-004 | Informational | **closed (accepted)** | Remains a Gate 2 user confirmation (17.3 item 1) |
| DR-005 | Low | **resolved** | `created_at` is bound as `LocalDateTime.now(ZoneOffset.UTC)`, which matches the existing `Clock.systemUTC()` semantics. `CURRENT_TIMESTAMP` and `LOCALTIMESTAMP` were rejected with reasons. There is a bracketing test in JdbcNoteRepositoryTest |
| DR-006 | Low | **resolved** | D-17 uses a version byte and length-prefixed UTF-16 code units, which is injective by construction. I verified that the existing code uses `title + '\u0000' + description` in UTF-8 (`NoteService` line 48), so the compatibility side effect R-12 is described correctly. NoteServiceTest includes the formerly colliding pairs |
| DR-007 | Low | **resolved** | D-16 treats Cf and Cc as blank, alongside whitespace and Zs. They are still allowed inside visible content. Cases for both failing and passing values are listed. Residual invisible categories: DR-018 (Informational) |
| DR-008 | Low | **resolved** | D-18 is the logging policy. For exceptions with a `DataAccessException` or `SQLException` cause chain, it logs class names, SQL state and error code only. It logs no bodies or note text and sets no framework DEBUG level. There is a sentinel-based log test. Wording nit: DR-020 |
| DR-009 | Medium (planner condition) | **deferred to planner (correct)** | Referenced in R-1 and 11.4. Carried as condition C-1 |
| DR-010 | Low | **resolved** | D-19 and section 12: no stage starts the app against `./data/notes-v2` without explicit user approval. Tests use only in-memory or `@TempDir` databases. A user-performed backup is recommended |
| DR-011 | Low | **resolved** | 11.1 determinism rules, plus the PerformanceTest and JdbcNoteRepositoryTest rows in 11.2 |
| DR-012 | Low | **resolved** | D-13 is reworded and section 11.3 is added. Chromium is additional evidence only, and Chrome and Edge are reported as skipped unless their own channel ran. Enforced by BrowserLaunchPolicyTest |
| DR-013 | Informational | **closed (accepted)** | The deletions of `JsonConfig` and `StrictJsonTest` remain Gate 2 approvals (17.3 items 3 and 6) |
| DR-014 | Low | **resolved** | D-15: no integrity-to-400 mapping, so violations give 500 through the generic handler. This is consistent with the existing handler, which has no such mapping (verified). There is a test in GlobalExceptionHandlerTest. The repository-level backstop tests stay |
| DR-015 | Informational | **open, non-blocking (orchestrator)** | The upstream wording still conflicts. This needs no architect action, and requirement content must not change |
| DR-016 | Informational | **closed (re-confirmed)** | 51 files are still present and match section 16. `pom.xml` is unmodified |
| DR-017 | Informational | **deferred to planner (correct)** | Referenced in the section 16 intro. Carried as condition C-2 |

### 9.6 New findings (iteration 2)

| Finding ID | Severity | Description | Evidence | Recommendation |
|---|---|---|---|---|
| DR-018 | Informational | **The D-16 blank rule still accepts some invisible-looking code points.** The documented limitation names only U+3164 (Lo). The following also count as content under D-16 and can look empty when they stand alone: nonspacing marks (Mn), for example the variation selectors U+FE00..U+FE0F and combining marks; U+2800 Braille pattern blank (So); the Hangul fillers U+115F and U+1160 (Lo); lone surrogates (Cs, rendered as a replacement glyph); and unassigned or private-use code points. These are contrived inputs for a single local user, and treating more categories as blank would risk rejecting legitimate text. So I do not ask for a rule change. | 03 section 7 "Validation rules" (known-limitation sentence), D-16; 01 REQ-025 | Developer: widen the known-limitation note in the `NonBlankTextValidator` Javadoc to "letter, mark, symbol, surrogate and unassigned code points count as content". Add one documenting "passes" case to `NoteRequestValidationTest`, for example U+FE0F alone. No architecture revision is needed. |
| DR-019 | Informational | **The 409 browser scenario depends on Playwright behaviour, and the evidence must say which path ran.** Playwright Java has had `Route.fetch()` since 1.29, so it exists in 1.65.1. Calling `Route.abort()` after `fetch()` is expected to be valid because `fetch()` does not resolve the route, but no one has run it in this project. `Route.fetch()` sends the request from Playwright's API client with the intercepted headers. So `LocalRequestFilter` sees the copied `Origin`, and a `Host` derived from the URL, and should accept it. If either assumption fails, the fallback is a simulated 409 through `route.fulfill`, which does not exercise the server. | 03 11.2 `NotesUiBrowserTest` row, R-13; existing `LocalRequestFilter` | Developer: implement the real path first and use the fallback only if the real path demonstrably fails. Record the reason in `06-implementation.md`. Verifier: report the scenario as "real 409" or "simulated 409", never as both. The server-side 409 path stays covered by `NotesApiIntegrationTest`. |
| DR-020 | Informational | **D-18 item (4) ("handled client errors are not logged") is not strictly true for 405.** Spring's `ResponseEntityExceptionHandler.handleHttpRequestMethodNotSupported` logs a WARN line through the `org.springframework.web.servlet.PageNotFound` logger before it calls `handleExceptionInternal`. The existing handler does not override that method. The line contains only the HTTP method, never note text, so there is no security impact. | 03 section 9 "Logging" item (4), D-18; existing `GlobalExceptionHandler` (overrides `handleExceptionInternal` but not `handleHttpRequestMethodNotSupported`) | Accept it as framework logging that contains no note text, and read D-18(4) as "not logged by the application". Tests must not assert an empty log for 405. They should keep using sentinel-absence assertions (11.1). No architecture revision is needed. |

### 9.7 Conditions carried into the implementation plan

The implementation planner must put these into `05-plan.md`. The user approves them at Gate 2.

- **C-1 (DR-009):**
  - (a) Record the base commit hash, and require a clean `src/` before the first overwrite.
  - (b) Copy section 16 into the plan file by file, with the disposition of each file, for Gate 2 approval.
  - (c) Delete only `M/ClockConfig.java`, `M/web/JsonConfig.java` and `T/web/StrictJsonTest.java`. No moves, no renames and no destructive git operations.
  - (d) Each task delivers its component together with its REQ-traced tests.
  - (e) At verification, run the non-browser suite (`-DexcludedGroups=browser`) before the browser suite.
- **C-2 (DR-017):** content that matches the existing code is acceptable when it is written against the REQ IDs and traced.
- **C-3 (Gate 2 items):** list the open user decisions of 03 section 17.3 (items 1-6) in the plan:
  - D-4 mandatory key;
  - D-7 keeping the filter;
  - the three deletions;
  - the new `NoteSummary.java`;
  - the file-by-file dispositions;
  - the behaviour changes (D-8, D-9, D-16 with option (b) available, and D-17 with R-12).
- **C-4 (D-19):** the real-data safeguard binds every later stage (developer, code-reviewer, verifier-release). No stage starts the app against `./data/notes-v2`, or opens, copies or modifies `data/notes-v2.mv.db`, without explicit user approval.
- **C-5 (DR-019):** the 409 browser scenario records whether the real or the simulated path ran.
- **C-6 (DR-018, DR-020):** the developer widens the validator's limitation note and adds one documenting test case. Log tests use sentinel-absence assertions only.
- **C-7:** the create check-order rules of 03 section 7 must not be weakened: framework-optional header binding, no `@Validated` on `NoteController`, and no constraint annotations on controller parameters. The code reviewer checks this explicitly.

### 9.8 Risks (iteration 2)

- R-1 (rebuild regression) is still the main delivery risk. C-1 mitigates it, but it cannot be removed at design time.
- R-12 (old-app keys replayed under the new fingerprint encoding give 409 instead of 200) is accepted. It requires a browser tab left open across the upgrade, and the 409 UI path keeps the values and shows the earlier note in the list.
- R-13 / DR-019: browser evidence for the 409 path may be simulated. It must be labelled as such.
- R-5: Chrome and Edge evidence may be skipped on this machine. It must be reported as skipped, never as passed.
- D-16 narrows accepted input. R-2 covers existing stored notes that would now fail validation on edit. The user may choose D-16 option (b) at Gate 2.
- After a lost response, a 409 and a resubmit, two notes can exist: the earlier values and the edited ones. This follows REQ-005 and Q-003, because the content is different. The conflict message tells the user to check the list. I accept this and record it for transparency.
- DR-015: the requirements wording inconsistency remains, and it is for the orchestrator.

### 9.9 Required Changes (iteration 2)

None for the architect. DR-018..DR-020 and C-1..C-7 are planner, developer or reviewer conditions. They do not require an architecture revision.

### 9.10 Final Recommendation (iteration 2)

- Status: **approved** (with conditions C-1..C-7 for `05-plan.md`)
- Iteration: 2 of 3
- Unresolved critical findings: 0
- Unresolved high findings: 0
- Open non-blocking items:
  - DR-009 (Medium, planner condition C-1)
  - DR-015 (Informational, orchestrator)
  - DR-017 (Informational, planner condition C-2)
  - DR-018, DR-019, DR-020 (Informational, developer and verifier conditions)
- Resolved in iteration 2: DR-001, DR-002, DR-003, DR-005, DR-006, DR-007, DR-008, DR-010, DR-011, DR-012, DR-014. Closed or accepted: DR-004, DR-013, DR-016.
- Approval required: Gate 2. The user approves the architecture together with the implementation plan. This review is not user approval.
- Next agent: `implementation-planner`.
