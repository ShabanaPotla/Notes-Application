---
run_id: "20261201-133702"
stage: design-review
agent: design-reviewer
status: approved
review_status: approved
iteration: 1
max_iterations: 3
inputs:
  - docs/runs/20261201-133702/01-requirements.md
  - docs/runs/20261201-133702/02-analysis.md
  - docs/runs/20261201-133702/03-architecture.md
  - src/ (read-only: NotesApiHandler, NoteService, JdbcNoteRepository, Database, RequestGuard, ErrorMapper, Main, app.js)
created: "2026-12-01"
---

# Design Review: Notes Application baseline (iteration 1 of 3)

Verdict: PASS. Review status `approved`, no blocking findings. Seven non-blocking findings (1 Medium, 3 Low, 3 Informational). The user's Gate 2 approval is still required and is not given here. No build or test was run; claims below come from reading code only.

## 1. Review summary

03-architecture.md describes the existing implementation in commit 2b63583 and does not invent a feature, which fits the Gate 1 answer to Q-012 ("enhancement, no specific delta, do not invent features"). I checked its main claims against the code and found them accurate, with one inaccuracy (F-2). The layering, the validate-before-persist order, the idempotent create, the single error mapper and the Host/Origin hardening are present as described. The architecture does not name a concrete enhancement. That is a planning concern, not a design defect (F-1).

## 2. Requirement coverage

| Group | Result | Notes |
|---|---|---|
| REQ-001 to REQ-018 | Covered | Traceability table (section 15) maps each to a real element. Spot-checked against `NoteService`, `JdbcNoteRepository`, `NotesApiHandler` and `app.js` (confirm, per-field errors, form kept on 400, in-flight disable, key reuse). |
| REQ-019, REQ-020, REQ-024 | Covered by design, no evidence yet | Architecture states this itself (R-6, P-1, P-2). Needs verification-stage evidence. |
| REQ-021 to REQ-023, REQ-025 | Covered | Catch-all in `NotesApiHandler.handle`, layering, delete confirm plus CHECK constraints, test layout. |
| REQ-026 to REQ-028 | Covered | No auth, loopback only, no pom or Java change. |
| Out-of-scope features | Excluded | No search, tags, pagination, export or auth proposed. |

No requirement is missing. No out-of-scope feature is introduced. P-1 to P-3 are test or documentation items only.

## 3. Findings

| ID | Severity | Blocking | REQ | Finding | Evidence | Recommended correction |
|---|---|---|---|---|---|---|
| F-1 | Medium | No | REQ-019, REQ-020, REQ-024 | The architecture is a baseline with no enhancement delta. If the user names none at Gate 2, the plan can only contain P-1 to P-3 and the verification work. The architecture says so (14.2) but does not state the fallback outcome. | 03-architecture.md sections 14.2 and the closing line; Q-012 answer | Architect or orchestrator: state at Gate 2 that "no delta" means the run delivers verification evidence and P-1 to P-3 only, with no production code change. Do not invent features. |
| F-2 | Low | No | REQ-021 | Section 5 says `NoteRepository`/`JdbcNoteRepository` do "retry on lock timeout then ServiceBusyException". That is true only for `createIdempotent` (MAX_ATTEMPTS = 2). `update`, `delete`, `findAll`, `findById` and `create` wrap `SQLException` into `PersistenceException`, which `ErrorMapper` returns as a generic 500, so a lock timeout there yields 500, not 503. Section 10 repeats the generalization. | JdbcNoteRepository lines 74-98 vs 101-129; ErrorMapper lines 40-47 | Correct the wording to "create only". Behavior is acceptable for a single local user. Add as a known limitation, not a code change. |
| F-3 | Low | No | REQ-007, REQ-016 | P-1 asserts wall-clock time (2 s) in a test. The project rule requires deterministic tests. A fixed bound on a loaded CI or dev machine can flake. | P-1; CLAUDE.md "Tests must be deterministic" | Keep P-1 optional. If accepted, use a generous bound on a tiny dataset and mark it as a smoke check. Or record measured timings in 08-verification.md and make no assertion. Let the user choose at Gate 2. |
| F-4 | Low | No | REQ-021 | Validation runs before the existence check on update, so `PUT` of an invalid body to a nonexistent id returns 400, not 404. REQ-010 says a nonexistent note gives an appropriate error and no change. Both satisfy "error, no change", but the architecture's section 10 sentence "Not found for update ... behaves identically" does not mention this order. | NoteService.update lines 37-39 | Add one sentence to the data flow documenting the order (400 before 404). No code change. |
| F-5 | Low | No | REQ-003, REQ-018 | `idempotency_key` rows are removed only when their note is deleted (cascade). Keys of live notes accumulate with no expiry. Also, replaying a key after the note was deleted creates a new note (code comment confirms). Not stated in the risks. | Database.createSchema; JdbcNoteRepository line 89 | Add to the risk table as accepted, low impact at single-user scale. No change. |
| F-6 | Informational | No | REQ-021, Security | Origin check passes when `Origin` is absent, and DELETE does not check Content-Type. Any local non-browser process can write. This is consistent with REQ-026 (no auth, loopback) and is already scoped by Q-014. Host check requires the exact bound port, which blocks DNS rebinding. | RequestGuard.checkOrigin | Mention in section 9 that non-browser local clients are trusted by design. No change. |
| F-7 | Informational | No | REQ-020 | `Main` sets `sun.net.httpserver.maxReqTime`/`maxRspTime`. These are JDK-internal properties, not a public API, so a future JDK may ignore them. Java 26 is also unverified locally (R-1). | Main lines 15-16 | Note in R-1 that the verification stage must confirm toolchain and these timeouts work, or treat them as best effort. |

No Critical or High findings.

## 4. Checklist results

- Requirement coverage: pass (F-1 note only).
- Correctness and separation of responsibilities: pass; dependency direction web to service to repository interface is real.
- Security: pass. Parameterized SQL, path validation, textContent-only rendering, CSP, body cap, no secrets in source. No credentials or external integrations at runtime. F-6 informational.
- Maintainability: pass. The hardening code (AD-9) is unrequested scope the architecture itself flags (R-5).
- Scalability and performance: appropriate for a single-user local app. The list is unbounded and has no pagination, which is acceptable at this scale, and pagination is out of scope.
- Reliability: pass with F-2 and F-5 as accuracy and risk notes.
- Testing: pass. Components are testable independently (repository interface, `FakeNoteRepository`, `TestClock`, in-memory H2). All 14 test classes listed in section 11 exist in `src/test`. F-3 on P-1.
- Dependencies: pass. None added; Java and pom unchanged (REQ-028).

## 5. Risks (unresolved, none blocking)

1. Build and tests are unexecuted this run. Nothing here proves the code compiles on JDK 26 or that tests pass. Verification must run `mvn test` and record real output.
2. REQ-019, REQ-020, REQ-024 have no evidence until P-1 and P-2 or equivalents are accepted and run.
3. A-001 to A-009 and Q-009 to Q-014 remain unconfirmed user defaults.
4. Gate 2 scope depends on the user (F-1).

## 6. Final recommendation

Approve the design for planning (`approved`). Architect revisions are optional: apply F-2, F-4 and F-5 wording fixes if convenient. They do not block the planner, and no second review iteration is required. Gate 2 approval of the architecture and plan remains with the user.

Next agent: `implementation-planner`.
