---
run_id: "20261218-145711"
stage: implementation-planning
agent: implementation-planner
status: approved (Gate 2); TASK-001..013 executed
inputs: [01-requirements.md, 03-architecture.md, 04-design-review.md]
created: "2026-12-18"
---

# Implementation Plan: KAN-12 consistent error responses

No pom.xml, Java version, dependency or UI change. Nothing below has been executed. Commands are proposed and will be run only in the implementation/verification stages after Gate 2.

## Tasks (dependency ordered)
| TASK | Description | Files | Depends on | Traces to |
|---|---|---|---|---|
| TASK-001 | Baseline: run the existing test suite (mvn test, scope to be approved) and record results as the pre-change baseline; note failures unrelated to this work. | none | - | NF4, REQ-004.6 |
| TASK-002 | Add web.InvalidIdException (RuntimeException). | web/InvalidIdException.java | TASK-001 | REQ-004.2 |
| TASK-003 | Add web.PathIdInterceptor: GET/PUT/DELETE only, read template var "id", strict [0-9]+ and Long.parseLong > 0, NumberFormatException -> InvalidIdException, pass through when absent; Javadoc stating precedence. | web/PathIdInterceptor.java | TASK-002 | REQ-004.1, .2, .5 |
| TASK-004 | Add web.WebConfig (WebMvcConfigurer, no constructor deps) registering the interceptor for /api/notes/{id}. | web/WebConfig.java | TASK-003 | REQ-004.2 |
| TASK-005 | GlobalExceptionHandler: add @ExceptionHandler(InvalidIdException) -> 400 ApiError "Id must be a positive whole number", empty fieldErrors, no id echoed. | web/GlobalExceptionHandler.java | TASK-002 | REQ-004.2, NF1 |
| TASK-006 | Update stale tests: NoteControllerTest zero/negative case now expects 400 (rename); NotesApiIntegrationTest nonNumericAndHugeIds... split/rename so 0 and -3 expect 400. | NoteControllerTest.java, NotesApiIntegrationTest.java | TASK-004, TASK-005 | REQ-004.2 (Q1) |
| TASK-007 | Add integration tests for ids: GET/PUT/DELETE x {abc, 99999999999999999999, 0, 00, -0, +0, -3, 0x0, -0x3, 0x10, +5} = 400 ApiError (status, error, message, fieldErrors, JSON content type); positive controls 007 and a normal id succeed. | NotesApiIntegrationTest.java | TASK-006 | REQ-004.1, .2 |
| TASK-008 | Add 404 tests for well-formed missing positive id on GET/PUT/DELETE with ApiError assertions. | NotesApiIntegrationTest.java | TASK-006 | REQ-004.3 |
| TASK-009 | Add body tests on POST and PUT: truncated JSON, non-JSON text, wrong field type, empty body = 400 ApiError, nothing stored, note unchanged after failed PUT. | NotesApiIntegrationTest.java | TASK-006 | REQ-004.4 |
| TASK-010 | Add precedence tests: PUT /api/notes/0 with bad body = 400 with the id message; PUT missing positive id with bad body = 400 (body before 404). | NotesApiIntegrationTest.java | TASK-006 | REQ-004.5 |
| TASK-011 | Add NF1 checks across all error cases: no 500, no stack/exception class text in body; server still serves afterwards. Optional small unit test of interceptor branches (non-GET/PUT/DELETE, absent variable, 19+ digits). | NotesApiIntegrationTest.java, optional web/PathIdInterceptorTest.java | TASK-007..010 | NF1, NF2 |
| TASK-012 | Run full suite (mvn test; browser tests only if environment permits and approved), record command, exit code, results, failed and skipped checks; classify each case as already-passing or fixed. Review GlobalExceptionHandlerTest and LocalRequestFilterTest outcomes. | docs/runs/20261218-145711/06-implementation.md, 08-verification.md | TASK-011 | REQ-004.6, NF3, NF4 |
| TASK-013 | Update CHANGELOG.md (precedence, stricter id rule, renamed tests) and root docs only where required (requirements.md, architecture.md, design-review.md, impl-plan.md, per CLAUDE.md root documents; decide at implementation). README untouched. | CHANGELOG.md | TASK-012 | REQ-004.5, .6 |

Blocked tasks: none. TASK-001 and TASK-012 require approval to run Maven commands in this environment.

## Requirement coverage
REQ-004.1 -> 003, 007 | .2 -> 002-007 | .3 -> 008 | .4 -> 009 | .5 -> 003, 010, 013 | .6 -> 001, 012 | NF1 -> 005, 011 | NF2 -> 011 | NF3 -> 012 | NF4 -> 001, 012.

## Risks
Interceptor/slice-test interplay (verify in TASK-012); stricter id forms (hex, octal, +, whitespace) now 400; browser tests may be unavailable in the environment (record as skipped, do not claim passed).

## Gate 2 approval needed
1. Approve 03-architecture.md (interceptor design, strict decimal id rule and the behavior change for hex/octal/+/whitespace ids).
2. Approve this task list (TASK-001 to TASK-013), including running Maven tests.
