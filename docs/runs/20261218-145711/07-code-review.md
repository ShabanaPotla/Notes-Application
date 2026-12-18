---
run_id: "20261218-145711"
stage: code-review
agent: code-reviewer
status: approved
verdict: approved
iteration: 1
max_iterations: 3
inputs: [01-requirements.md, 03-architecture.md, 05-plan.md, 06-implementation.md, CLAUDE.md, .claude/rules/*]
created: "2026-12-18"
---

# Code Review: KAN-12 consistent error responses

## 1. Summary
Read-only review of the uncommitted working tree. No mvn run by this reviewer, and no source was changed. Test results quoted from 06-implementation.md (322 tests, 0 failures) are the developer's claim and are not verified here. TASK-012 re-runs them.

Verdict: approved. There are no blocking findings. Two non-blocking items are listed.

## 2. Files reviewed
- M GlobalExceptionHandler.java
- A InvalidIdException.java, PathIdInterceptor.java, WebConfig.java
- M NoteControllerTest.java, NotesApiIntegrationTest.java
- A PathIdInterceptorTest.java
- pom.xml: `git diff -- pom.xml` is empty, so it is unchanged.

## 3. Checklist
- Correctness: pass.
  - The interceptor accepts only `[0-9]+` and `Long.parseLong > 0`. Overflow is caught as `NumberFormatException` and rejected.
  - Leading zeros are accepted as decimal.
  - Only GET, PUT and DELETE are checked, and the pattern `/api/notes/{id}` registers only the single-note route.
  - `getAttribute(URI_TEMPLATE_VARIABLES_ATTRIBUTE)` is set by the handler mapping before interceptors run, so reading `id` in `preHandle` is valid.
  - An `InvalidIdException` thrown from `preHandle` is resolved by the `@ControllerAdvice` handler.
  - It is registered ahead of the catch-all `Exception` handler, and Spring picks the most specific match.
  - Precedence is invalid id (400), then body (400), then missing note (404). The interceptor runs before argument resolution, so this holds.
- Security: pass.
  - The error message is constant and does not echo the input.
  - The regex is not exposed to backtracking.
  - There are no secrets, no new endpoints and no new dependencies.
  - `new PathIdInterceptor()` has no state, so it is thread-safe.
- Error handling: pass. It covers non-numeric, overflow, zero, negative, signed, hex, whitespace and non-ASCII digit ids. 404 handling is unchanged. The 500 path is unchanged and tested not to occur for these cases.
- Test coverage: pass. REQ-004.1 to .5 and NF1 and NF2 are covered at three levels.
  - Unit: `PathIdInterceptorTest`.
  - Slice: `NoteControllerTest`.
  - Integration: `NotesApiIntegrationTest`, with 11 ids x 3 methods, 404 on each method, 4 bad bodies on POST and PUT, a no-change check, precedence and positive controls.
  - `assertApiErrorShape` checks the full ApiError shape.
- Clarity: pass. Names are meaningful and each class has one job. The Javadoc states the precedence rule.
- DRY: pass. The shape assertions are in one helper. `BAD_IDS` and `BAD_BODIES` are shared constants.
- Dependency safety: pass. pom.xml is unchanged, and the tests use only existing dependencies.
- Traceability: pass. Tests carry TASK and REQ tags. 06-implementation.md maps TASK-002 to 011 to REQ-004.x.
  - REQ-004.6 classification and TASK-013 (CHANGELOG and root docs) remain open by design.

## 4. Findings
| ID | Severity | Blocking | Location | Description | Recommendation |
|---|---|---|---|---|---|
| CR-001 | Low | no | src/test/java/org/example/notes/web/NoteControllerTest.java line 17 | `import static org.mockito.ArgumentMatchers.anyLong;` is now unused, because its only user was the replaced test. `NoteNotFoundException` is still used (lines 134, 153 and 180). It compiles, but it is dead. | Remove the `anyLong` import. |
| CR-002 | Informational | no | 06-implementation.md "Deviations and notes" | The text says the imports are "possibly unused ... only if unused elsewhere". That is imprecise. `anyLong` is unused (CR-001) and `NoteNotFoundException` is used. | Correct the wording when the file is next updated. |
| CR-003 | Informational | no | PathIdInterceptor, PathIdInterceptorTest | `id.matches("[0-9]+")` recompiles the regex on each call. It is negligible at this scale. The unit test builds its `Map.of("id", id)` inside a lambda, which is fine. | None required. |

Not a defect, but record it in the verification stage: the trailing-slash id and unknown-route behavior is unchanged and untested (stated in 06-implementation.md as a known limitation).

## 5. Missing tests
None blocking.
- Optional: a trailing-slash or double-slash case.
- Optional: a negative control showing that POST is not intercepted. `PathIdInterceptorTest` covers this at unit level.
- The claim that the new tests would fail without the fix is unproven. The developer says so, and the verifier should classify each case as already-passing or fixed (REQ-004.6).

## 6. Security concerns
None.

## 7. Dependency concerns
None. pom.xml is unchanged (empty git diff).

## 8. Recommendation
Status: approved. The next agent is verifier-release, with TASK-012 (full `mvn test` with real evidence) and TASK-013 (CHANGELOG and root docs) still open. CR-001 is an optional cleanup that the developer may do before or after verification.
