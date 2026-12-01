---
run_id: "20261201-133702"
stage: code-review
agent: code-reviewer
status: approved
iteration: 1
max_iterations: 3
inputs:
  - docs/runs/20261201-133702/01-requirements.md
  - docs/runs/20261201-133702/03-architecture.md
  - docs/runs/20261201-133702/05-plan.md
  - docs/runs/20261201-133702/06-implementation.md
created: "2026-12-01"
---

# Code Review: Notes Application (enhancement run, no production change)

## 1. Review summary

Status: approved (iteration 1 of 3). No Critical, High or Medium findings. Five Low and two Informational findings, none blocking.

The Gate 2 approved scope was evidence only (no production change). I verified that claim against git, confirmed the recorded test evidence matches the on-disk Surefire reports, and reviewed the existing baseline (commit 2b63583) against the approved requirements. I did not run builds, per instruction. Test results below are the developer's recorded run, cross-checked against report files, not a result I executed.

## 2. Files reviewed

- Run artifacts: 01-requirements.md, 03-architecture.md, 05-plan.md, 06-implementation.md.
- Config: pom.xml, .gitignore.
- Main code (read in full): NotesApiHandler, RequestGuard, NoteValidator. Spot-checked: NotesServer, Database (JDBC URLs), NoteService (size), app.js (DOM sinks, confirm).
- Tests: file inventory (17 files); 12 test method names cited in the REQ map checked by grep.
- Not reviewed line by line: JdbcNoteRepository, Json, StaticResourceHandler, ErrorMapper, SecurityHeaders, style.css, remaining tests.

## 3. Verification of the no-change claim

| Check | Evidence | Result |
|---|---|---|
| No tracked file modified | `git diff --stat HEAD` empty; `git diff --cached --stat` empty | Confirmed |
| src/main, src/test, pom.xml untouched | `git status --short` lists only untracked `.claude/`, `.mcp.json.example`, `CLAUDE.md`, root docs, `docs/`; none under src or pom | Confirmed |
| Dependencies | pom.xml: H2 2.5.252 (runtime), Gson 2.15.0, JUnit Jupiter 5.14.4 (test), compiler 3.15.0, surefire 3.5.4, release 26. Matches REQ-028 | Unchanged |
| Secrets | `.env` and `.mcp.json` absent; both and `data/`, `*.mv.db`, `target/` are git-ignored; only `.mcp.json.example` exists (untracked). Keyword scan for password, secret, token, api key, private key outside docs and target returned no hits in src or pom | None found |
| Test evidence credible | 14 Surefire XML reports present, all `failures=0 errors=0 skipped=0`; NotesApiIntegrationTest report timestamp 2026-12-01 13:52:17, equal to the finish time recorded in 06; class and test counts match the 06 table (for example 11, 12, 13, 17, 18) | Consistent |
| Cited test names exist | 12 sampled method names each found once under src/test | Consistent |

Not independently confirmed: the 190 total and exit code 0 (I did not run Maven); I only summed consistency of class counts and report flags.

## 4. Checklist results

| Area | Result | Notes |
|---|---|---|
| Correctness vs requirements | Pass with documented gaps | API and persistence behaviour is mapped to REQ-001 to REQ-018 and REQ-021. UI behaviours have no automated evidence (see M-1). |
| Security | Pass | Loopback bind only, exact Host and Origin allow-lists, media type check, body cap enforced on the actual read (chunked safe), idempotency key regex, UI uses `textContent` (no `innerHTML` match), generic 500 body. |
| Error handling | Pass | Central catch maps all exceptions; nonnumeric and out-of-range ids give 404; 405 with Allow; 413, 415, 400 covered. |
| Test coverage | Pass for API, gap for UI | Normal, invalid, missing field, Not Found and failure cases all exist per the map. |
| Clarity | Pass | Small classes, clear names, Javadoc on guard and validator. |
| DRY | Pass, minor | See L-3. |
| Dependency safety | Pass | No change; see section 8. |
| Recorded-evidence honesty | Pass | 06 labels gaps, declines to claim UI or timing passes, notes the stale-compile caveat and single run. |

## 5. Findings

| ID | Severity | Location | Description | Impact | Recommended correction | Status |
|---|---|---|---|---|---|---|
| L-1 | Low | 06-implementation.md section 3.3, section 8 | "Nothing to compile - all classes are up to date": the 190-test run executed against previously compiled classes. | A stale `target/` could in theory mask a source and class mismatch. Impact is low because git shows src unchanged since the commit. | Verifier should run `mvn clean test` (or `mvn test` after clean) in Stage 8 and record that output. | Open, carry to verifier |
| L-2 | Low | 06 section 4 (REQ-025, REQ-020) | Determinism and the 2 s target are claimed only by design or by class-level timings from one run. 06 states this honestly. | Cannot be called "verified" for REQ-020 or REQ-025. | Verifier reports REQ-020 as "indirectly evidenced, not asserted" and REQ-025 as "one run"; optionally record a second consecutive run. | Open, carry to verifier |
| L-3 | Low | NotesApiHandler.create/update/delete | `checkOrigin` is repeated in all three write paths, and `checkContentType` in two. | Risk that a future write route omits a check. No current defect. | Optional: one `guardWrite(exchange)` helper. Not required for this run; no production change approved. | Open, deferred |
| L-4 | Low | RequestGuard.checkOrigin | A missing Origin header passes by design (non-browser local clients). Any local process can write. | Accepted by design (F-6, REQ-026 single local user). Not a defect. | Keep documented in PR package; PR hardening note task was dropped at Gate 2, so mention it in 09 or the PR risks if desired. | Accepted |
| L-5 | Low | 06 section 2 and 9 | 06 calls the next stage "Stage 6 review"; the fixed workflow numbers code review as stage 6 but run artifacts name it 07-code-review. Minor naming inconsistency only. | None. | None needed. | Informational |
| I-1 | Informational | NotesApiHandler.update | PUT and DELETE accept the request after body parsing only; no optimistic concurrency, so last write wins. | Acceptable for a single-user app (REQ-026). | None. | Accepted |
| I-2 | Informational | 06 section 8 | Design-review notes F-2, F-4, F-5 (wording) and Q-009 to Q-014 remain open by Gate 2 decision. | Documentation only. | Verifier to list as known limitations. | Carry |

No Critical, High or Medium findings.

## 6. Missing tests (for reporting as limitations, not defects)

- REQ-011 delete confirmation (`window.confirm` in app.js line 274): no automated test.
- REQ-019 usability and REQ-024 browser compatibility: no automated or manual evidence (TASK-007 dropped at Gate 2).
- UI parts of REQ-002 (success message), REQ-005 (empty message), REQ-008 (pre-filled form), REQ-015 (visible messages) and REQ-017 (form retention): server side tested, UI not.
- REQ-020: no timing assertion (TASK-006 option B by Gate 2 decision).
- No coverage report (no JaCoCo configured; adding one needs approval).

These are known, approved trade-offs. They must be reported as "no automated evidence", never as passes.

## 7. Security concerns

None blocking. No secrets in the working tree or tracked files; credential files ignored; no external calls, no push or PR performed. Gate 3 is still pending. The `sun.net.httpserver.*` properties in Main (F-7) are JDK-internal and best effort; not exercised by a test.

## 8. Dependency concerns

None found. Versions unchanged from the approved baseline. I did not run a vulnerability scan and make no claim about CVEs for H2 2.5.252, Gson 2.15.0 or JUnit 5.14.4; the verifier may state that no scan was performed. Java release 26 requires JDK 26, which is present (JDK 26.0.2 recorded in 06).

## 9. Final recommendation

Review status: approved. Evidence is credible, consistent with Surefire reports on disk, and appropriately limited. No code corrections are required.

Handoff to verifier-release with these carry-forwards:
1. Re-execute tests from a clean build (L-1) and record command, exit code and counts.
2. Report REQ-011, REQ-019, REQ-024, REQ-020 and the UI-only parts as gaps or indirect evidence (sections 6, L-2).
3. List the open items from I-2 and L-4 in the PR limitations and reviewer checklist.
4. No push or PR before Gate 3 approval.

Iteration log: iteration 1, outcome approved, no findings requiring developer action.
