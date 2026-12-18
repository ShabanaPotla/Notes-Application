---
run_id: "20261218-145711"
stage: implementation
agent: developer
status: TASK-001..011 complete; TASK-012, TASK-013 pending
inputs: [01-requirements.md, 03-architecture.md, 04-design-review.md, 05-plan.md]
gate_2: approved
created: "2026-12-18"
---

# Implementation: KAN-12 consistent error responses

No pom.xml, Java version, dependency, package or UI change. No commit, push or PR.

## TASK-001 Baseline (before any change)
- Command: `mvn test` (Maven 3.10.2 on PATH, Java 26.0.2, Spring Boot 4.2.0), run in the project root.
- Exit code: 0. BUILD SUCCESS, 01:14 min.
- Result: Tests run: 310, Failures: 0, Errors: 0, Skipped: 0. This included the browser tests (BrowserLaunchPolicyTest 4, BrowserLaunchTest 4, NotesUiBrowserTest 60, NotesUiTimestampsSearchPagingBrowserTest 36) and NotesApiIntegrationTest (23).
- No pre-existing failures.

## Task summary
| TASK | Result | File |
|---|---|---|
| 002 | Added `InvalidIdException` (RuntimeException) | src/main/java/org/example/notes/web/InvalidIdException.java (new) |
| 003 | Added `PathIdInterceptor`: GET/PUT/DELETE only, reads template variable "id", regex `[0-9]+` and `Long.parseLong > 0`, `NumberFormatException` mapped to rejection, passes through when method differs or variable/attribute is absent; Javadoc states precedence (id 400, then body 400, then 404) | .../web/PathIdInterceptor.java (new) |
| 004 | Added `WebConfig` (WebMvcConfigurer, no constructor deps) registering the interceptor for `/api/notes/{id}` | .../web/WebConfig.java (new) |
| 005 | `@ExceptionHandler(InvalidIdException)` returns 400 ApiError, message "Id must be a positive whole number", empty fieldErrors, id not echoed | .../web/GlobalExceptionHandler.java (modified) |
| 006 | NoteControllerTest zero/negative test replaced by `zeroNegativeAndNonDecimalIdsReturn400WithoutReachingTheService` (0, -5, 0x10, +5 give 400 with the id message, service never called). NotesApiIntegrationTest `nonNumericAndHugeIdsReturn400AndZeroOrNegativeReturn404` split into `nonNumericAndHugeIdsReturn400` and `zeroAndNegativeIdsReturn400` | src/test/.../web/NoteControllerTest.java, src/test/.../NotesApiIntegrationTest.java |
| 007 | `invalidIdsOnGetPutAndDeleteReturn400ApiError` (11 ids x 3 methods, full ApiError shape) and `leadingZeroAndNormalIdsAreStillAccepted` (007-style and normal id succeed) | NotesApiIntegrationTest.java |
| 008 | `missingPositiveIdReturns404ApiErrorOnGetPutAndDelete` | NotesApiIntegrationTest.java |
| 009 | `malformedBodyOnPostReturns400AndStoresNothing`, `malformedBodyOnPutReturns400AndLeavesNoteUnchanged` (truncated JSON, non-JSON text, wrong field type, empty body) | NotesApiIntegrationTest.java |
| 010 | `invalidIdWinsOverBadBodyAndBadBodyWinsOverMissingNote` | NotesApiIntegrationTest.java |
| 011 | Shared helper `assertApiErrorShape` (status, error, message, fieldErrors array, JSON content type, no "Exception", stack, or framework/class text in body); `noErrorCaseGives500AndServerKeepsServing`; new `PathIdInterceptorTest` (positive ids, 19+ digits and overflow, hex/sign/whitespace/non-ASCII digits, other methods, absent variable and attribute) | NotesApiIntegrationTest.java, src/test/.../web/PathIdInterceptorTest.java (new) |

## Requirement traceability
REQ-004.1: 003, 007 | REQ-004.2: 002-007 | REQ-004.3: 008 | REQ-004.4: 009 | REQ-004.5: 003 (Javadoc), 010 | NF1: 005, 011 | NF2: 011 (deterministic, no external deps, existing DB cleanup) | NF3: no pom/structure change, PackageStructureTest passes | NF4: baseline and sanity run. REQ-004.6 classification (already-passing vs fixed) is left to TASK-012; note that per AD-4 REQ-004.1 is now served by the interceptor for GET/PUT/DELETE.

## Sanity run (after TASK-011, not the TASK-012 verification)
- Command: `mvn test`, exit code 0, BUILD SUCCESS.
- Result: Tests run: 322, Failures: 0, Errors: 0, Skipped: 0 (310 baseline - 0 removed + 12 net new). NotesApiIntegrationTest 31, NoteControllerTest 20, PathIdInterceptorTest 4, GlobalExceptionHandlerTest 17 and LocalRequestFilterTest 28 pass unchanged, browser tests (104) pass. No retry was needed.
- Not independently proven: that the new id/body tests would have failed before the change (no pre-change run of them was made); classification belongs to TASK-012.

## Deviations and notes
- Message wording "Id must be a positive whole number" follows N-1 of the design review.
- Tests use only existing test dependencies (spring-test MockHttp*, AssertJ). `NoteControllerTest` retains now possibly-unused imports (`NoteNotFoundException`, `anyLong`) only if unused elsewhere; compilation is clean.
- A first attempt to batch the test edits by a shell script failed before executing anything; the edits were redone with the edit tools. No file was left in a partial state.

## Known limitations
- Behavior change to be confirmed at Gate 2 (done): hex, octal, plus-signed and whitespace-padded ids now return 400.
- Ids with a trailing slash remain a 404 as before (not covered by new tests).

## Remaining tasks
TASK-012 (final verification, other agent), TASK-013 (CHANGELOG.md and root docs).
