---
run_id: "20261215-023242"
stage: verification
agent: verifier-release
status: partially_passed
created: "2026-12-15"
---

# Verification: run 20261215-023242

## 1. Summary

Final verification status: **partially_passed**. The full automated suite passed in my own execution (303 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS). Four requirements are only partly evidenced (REQ-029, REQ-030, REQ-032, REQ-034). Code review is approved (iteration 1, no blocking findings). Nothing failed and nothing is blocked. Integration tests exist and ran (section 6).

## 2. Environment

| Item | Value |
|---|---|
| OS | Windows 11 Enterprise 10.0.26300 |
| Java | 26.0.2 (Oracle, `C:\Program Files\Java\jdk-26.0.2`) |
| Maven | 3.10.2 |
| Spring Boot | 4.2.0 (test banner); JUnit 6.1.3 and Surefire 3.6.1 (from stack traces in the output) |
| Branch / HEAD | main / d0a8e0e (working tree uncommitted) |
| pom.xml | unchanged (not in `git status`) |

## 3. Commands executed

| # | Command | Exit code | Purpose |
|---|---|---|---|
| 1 | `mvn -B test` (project root, output captured to a temp file) | 0 | Unit and integration verification |
| 2 | `git status --short`, `git diff --stat`, `git remote -v`, `gh auth status`, `git check-ignore`, grep for secrets | 0 | Read-only repository inspection |

No other build, no network write, no git write.

## 4. Actual evidence (command 1)

Run window 2026-12-15 08:31 to 08:32 (+05:30).

```
[INFO] Results:
[INFO] Tests run: 303, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  01:11 min
```

Two `ERROR ... GlobalExceptionHandler : Unexpected error` log lines appear in the output. They come from tests that deliberately throw a RuntimeException to check the 500 mapping; those tests passed. They are not failures.

## 5. Unit-level test results (per class, as printed by Surefire)

| Class | Tests | Fail | Err | Skip |
|---|---|---|---|---|
| service.NoteServiceTest | 21 | 0 | 0 | 0 |
| persistence.JdbcNoteRepositoryTest | 24 | 0 | 0 | 0 |
| web.NoteRequestValidationTest | 38 | 0 | 0 | 0 |
| web.NoteControllerTest | 24 | 0 | 0 | 0 |
| web.GlobalExceptionHandlerTest | 19 | 0 | 0 | 0 |
| web.LocalRequestFilterTest | 28 | 0 | 0 | 0 |
| web.StrictJsonTest | 10 | 0 | 0 | 0 |
| web.FilterRandomPortTest | 2 | 0 | 0 | 0 |
| PackageStructureTest | 6 | 0 | 0 | 0 |
| StaticUiGuardTest | 11 | 0 | 0 | 0 |
| TestIsolationTest | 2 | 0 | 0 | 0 |
| ContextLoadsTest | 3 | 0 | 0 | 0 |

## 6. Integration test results

Integration tests exist and were executed (Spring Boot context, H2, HTTP, browsers):

| Class | Tests | Fail | Err | Skip |
|---|---|---|---|---|
| NotesApiIntegrationTest | 22 | 0 | 0 | 0 |
| PersistenceRestartTest | 4 | 0 | 0 | 0 |
| PerformanceTest | 1 | 0 | 0 | 0 |
| browser.NotesUiBrowserTest (Playwright) | 80 | 0 | 0 | 0 |
| browser.BrowserLaunchTest | 4 | 0 | 0 | 0 |
| browser.BrowserLaunchPolicyTest | 4 | 0 | 0 | 0 |

Sum: 188 unit-level + 115 integration/browser = 303. Browser tests are 80 executions with none skipped (Surefire: Skipped 0). I did not inspect which concrete browser binaries ran beyond that (L-9).

## 7. Acceptance criteria matrix

PASS = implemented and covered by a test class that ran green in command 1. PARTIAL = covered with a stated gap. NOT EXECUTED = not run. The mapping of requirement to test class comes from test class names and the traceability table in 07-code-review.md section 9; I did not re-read every test body, so individual test method names are quoted only where 07-code-review.md names them.

| REQ | Verdict | Evidence |
|---|---|---|
| REQ-001 create option with title and description | PASS | `NotesUiBrowserTest`, `StaticUiGuardTest` |
| REQ-002 valid note saved in H2 | PASS | `JdbcNoteRepositoryTest`, `NotesApiIntegrationTest`, `PersistenceRestartTest` |
| REQ-003 success message after create | PASS | `#status` region: `StaticUiGuardTest`, `NotesUiBrowserTest` |
| REQ-004 new note appears in list | PASS | `NotesUiBrowserTest`, `NotesApiIntegrationTest` |
| REQ-005 no duplicate from repeated submission | PASS | Server-side `Idempotency-Key`: `NoteServiceTest`, `JdbcNoteRepositoryTest` (race, rollback, cascade), `NoteControllerTest`, `NotesApiIntegrationTest`, `PersistenceRestartTest`, browser lost-response flow. See L-3, L-4, L-8 |
| REQ-006 all notes listed from H2 | PASS | `JdbcNoteRepositoryTest`, `NotesApiIntegrationTest`, `PersistenceRestartTest` |
| REQ-007 list shows title, organised format | PASS | Title-only list (D-2); browser test `listShowsTheTitleOnlyWhileViewAndEditShowTheDescription` (named in 07 review) |
| REQ-008 select note to see full details | PASS | Same browser test (View shows description) |
| REQ-009 empty-state message | PASS | `NotesUiBrowserTest`, `NotesApiIntegrationTest` |
| REQ-010 updated information after modify or delete | PASS | `NotesUiBrowserTest` edit and delete flows |
| REQ-011 Edit option | PASS | `NotesUiBrowserTest` |
| REQ-012 edit shows existing values | PASS | `NotesUiBrowserTest` |
| REQ-013 title and description modifiable | PASS | `NotesUiBrowserTest`, `NotesApiIntegrationTest` |
| REQ-014 valid update saved | PASS | `JdbcNoteRepositoryTest`, `NotesApiIntegrationTest`, `PersistenceRestartTest` |
| REQ-015 success message after update | PASS | `NotesUiBrowserTest` |
| REQ-016 updated values in list | PASS | `NotesUiBrowserTest` (`s5EditChangesTheListedNote`) |
| REQ-017 update of nonexistent note gives error | PASS | API 404: `NotesApiIntegrationTest`, `NoteControllerTest`; UI 404 browser tests (07 review) |
| REQ-018 Delete option | PASS | `NotesUiBrowserTest` |
| REQ-019 confirmation before delete | PASS | `NotesUiBrowserTest` |
| REQ-020 confirmed delete removes note | PASS | `NotesUiBrowserTest`, `JdbcNoteRepositoryTest`, `NotesApiIntegrationTest` |
| REQ-021 cancel leaves note unchanged | PASS | `NotesUiBrowserTest` |
| REQ-022 success message after delete | PASS | `NotesUiBrowserTest` |
| REQ-023 delete of nonexistent note handled | PASS | `NotesApiIntegrationTest`, `NoteControllerTest` (404), UI 404 browser tests |
| REQ-024 title and description non-empty | PASS | `NoteRequestValidationTest` (38), `NoteControllerTest`, `NotesApiIntegrationTest` |
| REQ-025 whitespace-only rejected | PASS | `NoteRequestValidationTest`, `NoteServiceTest` |
| REQ-026 validation messages shown | PASS | `GlobalExceptionHandlerTest`, `NotesUiBrowserTest` |
| REQ-027 invalid note not saved, no overwrite on invalid update | PASS | `NotesApiIntegrationTest`, `NoteServiceTest`, `NoteControllerTest` |
| REQ-028 correct and resubmit | PASS | Browser validation and 409 flows keep typed values (07 review) |
| REQ-029 simple, user-friendly UI | PARTIAL | Qualitative only (Q-009 default); only functional UI tests ran |
| REQ-030 common operations under 2 s | PARTIAL | `PerformanceTest` (1 test, passed) covers key-less operations only; keyed create not timed (TASK-017 skipped, F-6) |
| REQ-031 invalid input does not crash | PASS | `GlobalExceptionHandlerTest`, `StrictJsonTest`, `NoteRequestValidationTest`, `NotesApiIntegrationTest` |
| REQ-032 modular code | PARTIAL | `PackageStructureTest` (6) enforces layering; otherwise qualitative (code review: good) |
| REQ-033 no unintended modification or deletion | PASS | Delete confirmation (browser tests), no overwrite on invalid update, idempotent create |
| REQ-034 modern desktop browsers | PARTIAL | `NotesUiBrowserTest` 80 executions, 0 skipped. Playwright-bundled engines; branded Chrome/Edge/Firefox not separately confirmed (L-9) |

Totals: 30 PASS, 4 PARTIAL (REQ-029, 030, 032, 034), 0 NOT EXECUTED, 0 failed.

## 8. Edge-case results

| Case | Result | Evidence |
|---|---|---|
| Not Found (GET/PUT/DELETE unknown id) | Pass | HTTP 404 tests in `NotesApiIntegrationTest`, `NoteControllerTest`; UI 404 browser tests |
| Missing fields | Pass | `NoteRequestValidationTest`, `StrictJsonTest`, `NoteControllerTest` |
| Invalid input (blank, whitespace, over-length, wrong types) | Pass | `NoteRequestValidationTest`, `StrictJsonTest` |
| Invalid or blank Idempotency-Key | Pass | `NoteControllerTest`, `NotesApiIntegrationTest` (400) |
| Same key, different content | Pass | 409 tests in service, controller, API and browser |
| Empty data | Pass | Empty-state browser test, empty-list API test |
| API failure / unexpected error | Pass | `GlobalExceptionHandlerTest` (500 body does not leak detail) |
| Persistence across restart | Pass | `PersistenceRestartTest` |
| Concurrent same-key creates | Pass | 4-thread repository test (class passed) |
| Two lost races (`IllegalStateException` path) | Not tested | F-5 |

## 9. Failed or skipped tests

None failed. None skipped (Skipped: 0 in every class and in the total). Untested paths are in section 10.

## 10. Known limitations

| ID | Limitation |
|---|---|
| L-1 | F-1 (Low, optional): NUL separator in the fingerprint is ambiguous for values containing U+0000. |
| L-2 | F-3 (Low, optional): `purgeExpiredKeys` runs on every keyed create with no index on `created_at`; negligible at single-user scale. |
| L-3 | F-4: deleting a note frees its key, so replaying that key afterwards creates a new note (tested, intended). |
| L-4 | F-5 (Low, optional): the "neither stored nor found" path after two lost races has no test and maps to 500. |
| L-5 | F-6: no timing check of the keyed create path; REQ-030 evidence covers key-less operations only. |
| L-6 | F-7 (Low, optional): stale comment at `static/app.js` line 156 ("It is not affected by client-side filtering"). Confirmed still present. |
| L-7 | F-2 (informational): blank-key `IllegalArgumentException` guard is unreachable through the controller. |
| L-8 | A page reload loses the client-side key (in memory only), so a resubmit after a reload can create a second note. A 409 for the same key with edited content may leave two notes if the user then submits the edited content as new. |
| L-9 | Browser status: 80 browser executions passed, none skipped, but I did not inspect which browser binaries ran. Edge and branded Chrome/Firefox are unconfirmed; earlier documents describe Playwright-bundled Chromium and Firefox. |
| L-10 | Java 26 with Spring Boot 4.2.0: official support not confirmed by the Spring project (also stated in root `CHANGELOG.md`). Build and tests pass on JDK 26.0.2. Mockito prints a dynamic-agent warning. |
| L-11 | `gson` stays declared and unused (D-3); TASK-018 and TASK-021 not implemented, by decision. |
| L-12 | Search removed by user decision D-4; timestamps and paging out of scope (Q-002). |
| L-13 | REQ-029 and REQ-032 are qualitative by approved default. |

## 11. Quality checks

- Build: BUILD SUCCESS, exit 0.
- Code review: approved, iteration 1 of 3, no blocking findings.
- Security: no secrets in the change set. The only grep hit for "secret" is the test string `secret internal detail jdbc:h2:file`, used to assert the 500 response does not leak it. No `.env` or `.mcp.json` in `git status`; `data/` and `target/` are git-ignored. `pom.xml` unchanged, no new dependencies.
- Scope: 18 modified files, 5 new source files and the run directory; all relate to approved tasks. No unrelated changes found.

## 12. Final verification status

**partially_passed.** All executed tests passed. The partial items are REQ-029, REQ-030, REQ-032 and REQ-034 as described. Gate 3 has not been requested here; no GitHub write was performed.
