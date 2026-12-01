---
run_id: "20261201-133702"
stage: implementation-planning
agent: implementation-planner
status: submitted
inputs:
  - docs/runs/20261201-133702/01-requirements.md
  - docs/runs/20261201-133702/03-architecture.md
  - docs/runs/20261201-133702/04-design-review.md
iteration: 1
created: "2026-12-01"
---

# Implementation Plan: Notes Application (enhancement run, no named delta)

Status: submitted, awaiting Gate 2 human approval. NOT approved. No build or test was run while writing this plan.

Preconditions checked: Gate 1 approved (per architecture header and state.json reference, Q-012 answered "enhancement, no specific delta, do not invent features"). Design review is PASS (`approved`, no blocking findings, F-1 to F-7 non-blocking). Architecture is submitted and its acceptance is part of Gate 2.

## 1. Implementation overview

**The user named no enhancement delta. Therefore this plan contains NO production code change.** No file under `src/main`, no `pom.xml`, no dependency, no Java release and no project structure change is planned (REQ-028). The existing implementation (commit `2b63583`) is the baseline.

The run delivers:

1. Verification evidence for the existing implementation: toolchain check (JDK 26) and a real `mvn test` run with recorded output (REQ-025, REQ-028).
2. Optional items proposed in the architecture (P-1, P-2, P-3), each needing an explicit accept or drop at Gate 2.
3. Optional doc-only wording fixes from the design review (F-2, F-4, F-5).

This is the fallback outcome described in design-review finding F-1. If the user names a real delta at Gate 2, the architecture must be revised first and this plan re-issued. No feature is invented here.

## 2. Task breakdown

Complexity scale: XS, S, M (relative). "Owner" is the agent that performs it after Gate 2.

### TASK-001 Confirm run preconditions and the no-production-change baseline
- Description: Confirm Gate 1 and Gate 2 approvals in state.json, record the starting git state, and record that `src/main` and `pom.xml` are unchanged at start (`git status`, `git diff --stat`). Read-only.
- Requirements: REQ-028, REQ-022
- Files: none modified; reads `state.json`, git state
- Dependencies: Gate 2 approval
- Priority: P0 | Complexity: XS | Owner: developer
- Acceptance criteria: Output shows Gate 2 approved; `git diff` of `pom.xml` and `src/main` is empty at start; result recorded in 06-implementation.md.
- Testing: none (inspection).
- Blocked: Yes, by Gate 2.

### TASK-002 Toolchain check (JDK 26 and Maven)
- Description: Run `java -version`, `mvn -version` and report the JDK that Maven uses, against `maven.compiler.release` 26 in pom.xml. Record exact output. Covers R-1 and F-7 (confirm JDK 26 availability; the `sun.net.httpserver.maxReqTime/maxRspTime` properties in `Main` are JDK-internal and treated as best effort).
- Requirements: REQ-028, REQ-027, REQ-025
- Files: none modified
- Dependencies: TASK-001
- Priority: P0 | Complexity: XS | Owner: developer
- Acceptance criteria: Real command output and exit codes recorded. If JDK 26 is not available, TASK-003 is marked blocked and the issue is escalated to the user. The Java release in pom.xml is NOT lowered or changed.
- Testing: none.
- Blocked: Yes, by TASK-001. Outcome may block TASK-003 (needs user decision to install JDK 26 or choose another approved path).

### TASK-003 Run the full existing test suite and record real output
- Description: Run `mvn test` from the project root. Record command, exit code, tests run/failed/errors/skipped, any failing test names, and skipped checks. Old files in `target/surefire-reports` are not evidence. If it fails with a transient cause, retry once; otherwise report the failure honestly and do not change production code to fix it without approval.
- Requirements: REQ-025, REQ-001 to REQ-018 (existing test coverage), REQ-021
- Files: none modified (writes `target/`, which is a build output)
- Dependencies: TASK-002
- Priority: P0 | Complexity: S | Owner: developer (executes), verifier-release (re-executes in Stage 8)
- Acceptance criteria: Actual output captured in 06-implementation.md; no result is claimed that was not executed; failures listed.
- Testing: the 14 existing test classes listed in 03-architecture.md section 11.
- Blocked: Yes, by TASK-002.

### TASK-004 Map executed tests to requirements
- Description: From the TASK-003 results, produce a REQ-to-test-class table for REQ-001 to REQ-018, REQ-021, REQ-025, marking any requirement with no automated test as "no automated evidence" (for example REQ-019, REQ-020, REQ-024 per R-6). Based on reading existing tests only; no new code.
- Requirements: REQ-001 to REQ-018, REQ-019, REQ-020, REQ-021, REQ-024, REQ-025
- Files: none modified (output in 06-implementation.md)
- Dependencies: TASK-003
- Priority: P1 | Complexity: S | Owner: developer
- Acceptance criteria: Every REQ in scope appears with either a test class name that was actually run, or an explicit gap.
- Testing: none.
- Blocked: Yes, by TASK-003.

### TASK-005 Confirm no unapproved production or build change
- Description: After all tasks, run `git status` and `git diff --stat` and confirm no change under `src/main`, to `pom.xml`, or to dependencies. Also confirm no `.env`, `.mcp.json` or `data/` content is staged.
- Requirements: REQ-028, REQ-026
- Files: none modified
- Dependencies: TASK-003 and any accepted optional task
- Priority: P0 | Complexity: XS | Owner: developer
- Acceptance criteria: Diff shows only files from accepted tasks (test or doc files). Result recorded.
- Testing: none.
- Blocked: Yes, by TASK-003.

### TASK-006 (OPTIONAL, P-1) Add a 2-second smoke timing test
- Description: Add one JUnit 5 test in `src/test/java` that creates, lists, gets, updates and deletes against in-memory H2 on a tiny dataset and checks each operation finishes within a generous fixed bound, labelled as a smoke check. Uses existing JUnit only; no pom or dependency change. Test-only; no production code.
  - F-3 determinism concern: a wall-clock assertion can flake on a loaded machine and conflicts with the "tests must be deterministic" rule. Gate 2 must choose one option:
    - Option A: add the assertion with a generous bound (smoke check), or
    - Option B (recommended by the design review as the safer path): do not add a test; record measured timings in 08-verification.md with no assertion.
    - Option C: drop P-1.
  - Dataset size is unconfirmed (Q-009); a tiny dataset is assumed.
- Requirements: REQ-020, REQ-025
- Files: one new test class under `src/test/java/...` (name per existing conventions)
- Dependencies: TASK-003 (suite is green first), Gate 2 option choice
- Priority: P2 | Complexity: S | Owner: developer
- Acceptance criteria: Option A: test runs repeatedly (at least 3 consecutive local runs recorded) and passes; no flakiness observed; no production change. Option B: measured timings recorded with the method stated. Option C: task closed as dropped.
- Testing: the new test itself, then `mvn test` re-run with real output recorded.
- Blocked: Yes. Needs explicit user choice (A, B or C). Needs user approval only if it were to touch pom.xml, which it must not.

### TASK-007 (OPTIONAL, P-2) Manual browser checklist for usability and compatibility
- Description: Prepare a short manual checklist (create, list, view, edit, delete with confirm, validation messages, empty message) for current stable Chrome, Edge and Firefox (A-009). The user or verifier runs it; results are recorded in 08-verification.md as executed or as "not executed". No code.
- Requirements: REQ-019, REQ-024, REQ-005, REQ-011
- Files: documentation only (checklist text in 06-implementation.md, results in 08-verification.md)
- Dependencies: TASK-003
- Priority: P2 | Complexity: S | Owner: developer (checklist), verifier-release or user (execution)
- Acceptance criteria: Checklist exists; each browser row is marked pass, fail or not executed with no invented results.
- Testing: manual.
- Blocked: Yes. Needs Gate 2 opt-in. Running it needs the app started locally and a human browser session.

### TASK-008 (OPTIONAL, P-3) Record hardening retention in the PR package
- Description: In 09-pr-package.md (Stage 8) state that Host, Origin, CSP and body-cap hardening is retained under AD-9 pending Q-014, and mention F-6 (non-browser local clients are trusted by design).
- Requirements: REQ-021, REQ-023
- Files: documentation only (`docs/runs/20261201-133702/09-pr-package.md`)
- Dependencies: Stage 8 (verifier-release), Gate 2 opt-in
- Priority: P3 | Complexity: XS | Owner: verifier-release
- Acceptance criteria: PR package contains the statement; no code change.
- Testing: none.
- Blocked: Yes, by Stage 8 and the opt-in.

### TASK-009 (OPTIONAL, doc-only, F-2) Correct retry/503 wording in the architecture
- Description: Change sections 5 and 10 of 03-architecture.md so that "retry on lock timeout then ServiceBusyException" applies to idempotent create only; lock timeouts in update, delete, find and plain create map to `PersistenceException` and 500. Add to known limitations. No code change.
- Requirements: REQ-021
- Files: `docs/runs/20261201-133702/03-architecture.md` (architect-owned artifact)
- Dependencies: Gate 2 opt-in
- Priority: P3 | Complexity: XS | Owner: architect
- Acceptance criteria: Wording matches `JdbcNoteRepository` behaviour; no design change.
- Testing: none.
- Blocked: Yes. Architecture artifact edits belong to the architect and need Gate 2 approval of the revision; the developer must not change it.

### TASK-010 (OPTIONAL, doc-only, F-4) Document 400-before-404 order on update
- Description: Add one sentence to the update data flow in 03-architecture.md: validation runs before the existence check, so an invalid body for a nonexistent id returns 400, not 404 (both give error and no change, REQ-010).
- Requirements: REQ-010, REQ-021
- Files: `docs/runs/20261201-133702/03-architecture.md`
- Dependencies: Gate 2 opt-in
- Priority: P3 | Complexity: XS | Owner: architect
- Acceptance criteria: Sentence added; consistent with `NoteService.update`.
- Testing: none.
- Blocked: Yes (same reason as TASK-009).

### TASK-011 (OPTIONAL, doc-only, F-5) Add idempotency-key accumulation to the risk table
- Description: Add a risk row to 03-architecture.md: `idempotency_key` rows are removed only on note deletion (cascade); keys of live notes accumulate; replaying a key after the note was deleted creates a new note. Accepted, low impact at single-user scale. Optionally add F-6 (non-browser local clients trusted by design) to section 9.
- Requirements: REQ-003, REQ-018
- Files: `docs/runs/20261201-133702/03-architecture.md`
- Dependencies: Gate 2 opt-in
- Priority: P3 | Complexity: XS | Owner: architect
- Acceptance criteria: Risk row present and marked accepted.
- Testing: none.
- Blocked: Yes (same reason as TASK-009).

### TASK-012 Write implementation record
- Description: Write 06-implementation.md containing task results, real command output from TASK-002 and TASK-003, the REQ-to-test map (TASK-004), outcomes of optional tasks (accepted, dropped, done), and a statement that no production code changed.
- Requirements: REQ-025, REQ-028; traceability of all in-scope REQs
- Files: `docs/runs/20261201-133702/06-implementation.md`
- Dependencies: TASK-003, TASK-004, TASK-005 and any accepted optional task
- Priority: P0 | Complexity: S | Owner: developer
- Acceptance criteria: Every task has a status; no unexecuted result is described as passed.
- Testing: none.
- Blocked: Yes, by the tasks above.

## 3. Dependency order

```
Gate 2 approval
  -> TASK-001 -> TASK-002 -> TASK-003 -> TASK-004
                              |-> TASK-006 (opt, P-1, needs option A/B/C)
                              |-> TASK-007 (opt, P-2)
  Doc-only, independent of build: TASK-009, TASK-010, TASK-011 (opt, architect)
  TASK-003 + accepted optional tasks -> TASK-005 -> TASK-012
  Stage 8 (verifier-release): TASK-008 (opt, P-3)
```

## 4. Priority

| Priority | Tasks | Count |
|---|---|---|
| P0 | TASK-001, TASK-002, TASK-003, TASK-005, TASK-012 | 5 |
| P1 | TASK-004 | 1 |
| P2 | TASK-006 (opt), TASK-007 (opt) | 2 |
| P3 | TASK-008 (opt), TASK-009 (opt), TASK-010 (opt), TASK-011 (opt) | 4 |
| Total | | 12 (6 required, 6 optional) |

Required: TASK-001 to TASK-005 and TASK-012. Optional: TASK-006 to TASK-011.

## 5. Blocked tasks

| Task | Blocked by |
|---|---|
| TASK-001 to TASK-005, TASK-012 | Gate 2 approval, then the dependency chain in section 3 |
| TASK-003 | Possible JDK 26 absence (TASK-002); needs user decision, no pom or Java change |
| TASK-006 | Gate 2 decision A, B or C (F-3 determinism concern) |
| TASK-007 | Gate 2 opt-in; a human browser session |
| TASK-008 | Gate 2 opt-in and Stage 8 |
| TASK-009, TASK-010, TASK-011 | Gate 2 opt-in; architect must edit the architecture artifact |

User approval needed: Gate 2 (this plan and the architecture), plus accept/drop for each optional task. pom.xml, dependency and Java release changes: none planned and none permitted without separate approval.

## 6. Testing plan

- Existing suite: `mvn test` (JUnit Jupiter 5.14.4, 14 test classes). Record command, exit code, counts, failures, skipped checks. Never claim a pass that was not executed.
- Deterministic by construction: in-memory H2 with unique names, `TestClock`, fake repository, ephemeral port; no external services.
- New tests: only TASK-006 if accepted (option A). After it, rerun the full suite.
- Manual: TASK-007 checklist, results recorded as executed or not executed.
- Final re-execution of tests by verifier-release in Stage 8 for 08-verification.md.

## 7. Risks

| ID | Risk | Mitigation |
|---|---|---|
| PR-1 | JDK 26 not installed locally; build cannot run (R-1) | TASK-002 detects it; escalate to the user; do not change the pom |
| PR-2 | An existing test fails or is flaky | Retry transient failure once; report honestly; no production fix without approval |
| PR-3 | P-1 wall-clock test flakes (F-3) | Prefer option B (record timings) or generous bound; mark as smoke check |
| PR-4 | REQ-019, REQ-020, REQ-024 remain without strong evidence | TASK-004 states gaps; TASK-006 and TASK-007 if accepted |
| PR-5 | The user names a real delta later | Revise architecture before re-planning (F-1); no invented features |
| PR-6 | Editing architecture wording silently changes design | Doc-only, architect-owned, wording corrections only (TASK-009 to TASK-011) |
| PR-7 | A-001 to A-009 and Q-009 to Q-014 remain unconfirmed defaults | Keep documented; confirm at Gate 2 if desired |

## 8. Requirement-to-task traceability

| REQ | Tasks |
|---|---|
| REQ-001 to REQ-018 | TASK-003, TASK-004 (existing tests as evidence); no new code. REQ-010 also TASK-010; REQ-003, REQ-018 also TASK-011 |
| REQ-019 | TASK-004 (gap), TASK-007 (optional) |
| REQ-020 | TASK-004 (gap), TASK-006 (optional) |
| REQ-021 | TASK-003, TASK-008, TASK-009, TASK-010 |
| REQ-022 | TASK-001, TASK-004 |
| REQ-023 | TASK-008 |
| REQ-024 | TASK-004 (gap), TASK-007 (optional) |
| REQ-025 | TASK-002, TASK-003, TASK-004, TASK-006, TASK-012 |
| REQ-026 | TASK-005 |
| REQ-027 | TASK-002 |
| REQ-028 | TASK-001, TASK-002, TASK-005, TASK-012 |

Every REQ-001 to REQ-028 is traced to at least one task.

## 9. Implementation sequence

1. Gate 2: user approves architecture and this plan, and chooses accept/drop for P-1 (option A, B or C), P-2, P-3, F-2, F-4, F-5.
2. TASK-001, then TASK-002 (stop and escalate if JDK 26 is missing).
3. TASK-003 (real `mvn test`), then TASK-004.
4. Accepted optional tasks: TASK-006, TASK-007; TASK-009 to TASK-011 may run at any time after Gate 2 (architect).
5. TASK-005, then TASK-012 (06-implementation.md).
6. Code review (Stage 6), verification (Stage 7), then TASK-008 in the PR package (Stage 8).

## 10. Approval

- Status: submitted
- Gate 2 user approval: PENDING (not approved)
- Approved by: n/a
- Next agent after Gate 2: developer
