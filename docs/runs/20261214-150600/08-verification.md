---
run_id: "20261214-150600"
stage: verification
agent: verifier-release
status: passed (all executed checks passed; see skipped checks)
inputs: [06-implementation.md, 07-code-review.md]
created: "2026-12-14"
---

# Verification

## Command and result
- Command: `mvn -o test` (run from the repository root, JDK 26.0.2, Apache Maven 3.10.2, offline mode)
- Exit code: 0
- Result: BUILD SUCCESS. Tests run: 310, Failures: 0, Errors: 0, Skipped: 0.
- Earlier run in this stage (before a test fix): 310 run, 0 failures, 4 errors, all in NotesUiBrowserTest.s1EmptyStateIsShownOnlyAfterASuccessfulEmptyList (one per browser). Cause: the test intercepted the URL glob `**/api/notes`, which no longer matched because the page now requests `/api/notes?limit=10&offset=0`. The test glob was updated to `**/api/notes*`; the test then passed alone (4 run, 0 failures) and the full suite was re-run with the result above.

## Per class (final run)
| Class | Tests | Failures/Errors |
|---|---|---|
| browser.BrowserLaunchPolicyTest | 4 | 0 |
| browser.BrowserLaunchTest | 4 | 0 |
| browser.NotesUiBrowserTest (existing UI scenarios, 4 browsers) | 60 | 0 |
| browser.NotesUiTimestampsSearchPagingBrowserTest (new, 9 scenarios x 4 browsers) | 36 | 0 |
| ContextLoadsTest | 3 | 0 |
| NotesApiIntegrationTest | 23 | 0 |
| PackageStructureTest | 6 | 0 |
| PerformanceTest | 1 | 0 |
| persistence.JdbcNoteRepositoryTest | 22 | 0 |
| PersistenceRestartTest | 3 | 0 |
| service.NoteServiceTest | 19 | 0 |
| StaticUiGuardTest | 12 | 0 |
| TestIsolationTest | 2 | 0 |
| web.FilterRandomPortTest | 2 | 0 |
| web.GlobalExceptionHandlerTest | 17 | 0 |
| web.LocalRequestFilterTest | 28 | 0 |
| web.NoteControllerTest | 20 | 0 |
| web.NoteRequestValidationTest | 38 | 0 |
| web.StrictJsonTest | 10 | 0 |

## Requirement evidence
| Requirement | Evidence (executed) |
|---|---|
| AC-002.1 to 002.4 | NotesApiIntegrationTest (timestamps present, update keeps createdAt and moves updatedAt, client-supplied createdAt not honoured), JdbcNoteRepositoryTest, NoteServiceTest, NoteControllerTest (five fields) |
| AC-002.3 migration | JdbcNoteRepositoryTest.migrationAddsTimestampColumnsToAnOldTableWithoutLosingRows (old table, schema applied twice, row kept). Not run against a real copy of ./data/notes-v2. |
| AC-003.1 to 003.4 | NotesApiIntegrationTest, NoteControllerTest, JdbcNoteRepositoryTest, NoteServiceTest (search, paging, X-Total-Count, invalid params 400, offset beyond total, wildcards) |
| UI-002.1 to 002.3 | NotesUiTimestampsSearchPagingBrowserTest on Chromium, Firefox, Edge and Chrome as configured by BrowserMatrix |
| UI-003.1 to 003.4 | NotesUiTimestampsSearchPagingBrowserTest (count text, pager, page-size selector, search resets to page 1, clear, delete last on page, create goes to page 1, empty database) |
| Existing behaviour (regression) | NotesUiBrowserTest (60), the other existing classes above |

## Skipped or not done
- UI-003.5 (stale response guard) and UI-003.6 (server error during search keeps the last list): implemented in app.js but no dedicated automated test; not verified by a test. (The existing S1 test covers a failing list request on first load only.)
- No manual visual check of the page was performed (no screenshots reviewed).
- Migration was not tried against a real existing ./data/notes-v2 file.
- No Maven goal other than `test` was run (no `package`, no `scripts/smoke-test.ps1`).
- Deferred requirements (REQ-001, 004, 005, 006, 007, 008) were not implemented or verified.
- Browser versions are those provided by the Playwright installation on this machine.

## Output documentation check
README (features, API table, note shape), CHANGELOG and root documents (requirements.md, architecture.md, design-review.md, impl-plan.md) updated. pom.xml is unchanged (git diff against HEAD is empty for it).
