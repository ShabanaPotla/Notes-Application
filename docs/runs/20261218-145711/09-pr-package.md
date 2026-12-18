---
run_id: "20261218-145711"
stage: pull-request
agent: verifier-release
status: prepared - NOT pushed, NO PR created (Gate 3 authorization PENDING)
created: "2026-12-18"
---

# PR Package (draft) - KAN-12 consistent error responses

**Nothing has been committed, pushed or opened. Gate 3 authorization is pending.** No external write may happen until the user explicitly approves.

## Delivery target (for Gate 3)
- GitHub account: ShabanaPotla
- Repository: https://github.com/ShabanaPotla/Notes-Application
- Proposed source branch: `feature/kan-12-consistent-error-responses` (to be created from the current local branch `codemie_project`; not created yet)
- Base (target) branch: `main`
- Note: the earlier run 20261214-150600 also has an unpushed package (branch feature/notes-timestamps-search-paging). The root documents in this working tree now carry this run's content.

## Files changed (working tree, uncommitted)
Production code (web package):
- `src/main/java/org/example/notes/web/InvalidIdException.java` (new)
- `src/main/java/org/example/notes/web/PathIdInterceptor.java` (new)
- `src/main/java/org/example/notes/web/WebConfig.java` (new)
- `src/main/java/org/example/notes/web/GlobalExceptionHandler.java` (modified, +5)

Tests:
- `src/test/java/org/example/notes/NotesApiIntegrationTest.java` (modified)
- `src/test/java/org/example/notes/web/NoteControllerTest.java` (modified)
- `src/test/java/org/example/notes/web/PathIdInterceptorTest.java` (new)

Docs: `CHANGELOG.md`, `requirements.md`, `architecture.md`, `design-review.md`, `impl-plan.md`, and `docs/runs/20261218-145711/` (01 to 09, state.json).
Not changed: pom.xml, README, UI.

### git diff --stat (tracked files, before staging; new files are untracked)
```
 CHANGELOG.md                                       |  18 +++
 architecture.md                                    |  85 +++++++-------
 design-review.md                                   | 121 +++++++++++++++-----
 impl-plan.md                                       |  53 +++++----
 requirements.md                                    | 119 +++++++-------------
 .../example/notes/web/GlobalExceptionHandler.java  |   5 +
 .../org/example/notes/NotesApiIntegrationTest.java | 122 ++++++++++++++++++++-
 .../org/example/notes/web/NoteControllerTest.java  |  14 +--
 8 files changed, 360 insertions(+), 177 deletions(-)
```
Untracked: 4 new Java files (InvalidIdException 9 lines, PathIdInterceptor 55, WebConfig 15, PathIdInterceptorTest 53) and docs/runs/20261218-145711/. The full diff (`git diff` plus the new files) must be shown to the user at Gate 3.

## Verification results
`mvn test`: exit code 0, BUILD SUCCESS, Tests run: 322, Failures: 0, Errors: 0, Skipped: 0 (baseline 310; 12 net new; includes 104 Playwright browser tests). Details in 08-verification.md. Final status: passed. Code review approved (07-code-review.md, CR-001 fixed).

## Changelog (from CHANGELOG.md)
- Strict decimal id rule on GET/PUT/DELETE `/api/notes/{id}`: positive whole number within `long`, otherwise 400 with the standard error body and message "Id must be a positive whole number".
- Hex, signed (`+5`), whitespace-padded and non-ASCII-digit ids now 400. Leading zeros are still decimal.
- Zero and negative ids now 400 instead of 404. Positive missing ids still 404.
- PUT precedence: invalid id 400, then invalid body 400, then missing note 404.
- Tests renamed: `nonNumericAndHugeIdsReturn400AndZeroOrNegativeReturn404` split into two; `zeroAndNegativeIdsAreLookedUpAndReturn404` replaced.

## PR title
Return consistent 400/404 error responses for note ids and bodies (KAN-12)

## PR description

### Summary
Makes error handling for `/api/notes/{id}` and note create/update bodies consistent and verified (KAN-12, REQ-004). Note ids are now validated by one strict rule before the controller runs, so every invalid id returns a 400 with the standard error body. New integration tests pin down the 400/404 behaviour for ids and malformed JSON.

### Changes Made
- New `PathIdInterceptor`, `InvalidIdException` and `WebConfig`: for GET, PUT and DELETE on `/api/notes/{id}` the id must be decimal digits, greater than zero and fit in a `long`. Otherwise the request gets 400 "Id must be a positive whole number".
- `GlobalExceptionHandler` maps the new exception to the standard `ApiError` (400, empty `fieldErrors`, id not echoed).
- Behaviour change: zero and negative ids now return 400 (were 404). Hex, `+5`, whitespace-padded and non-ASCII-digit ids now return 400 (accepted before by Spring's conversion, by analysis). Leading zeros such as `007` still work.
- PUT precedence: invalid id (400), invalid body (400), missing note (404).
- Tests: 8 new or changed integration tests in `NotesApiIntegrationTest` (invalid ids x 3 methods, missing ids, malformed bodies on POST and PUT, precedence, no-500), a shared `ApiError` shape assertion, new `PathIdInterceptorTest`, and the `NoteControllerTest` zero/negative test replaced. One old integration test split and renamed.
- Docs: CHANGELOG, root requirements/architecture/design-review/impl-plan, run artifacts.
- No pom.xml, Java version, dependency, package or UI change.

### Test Evidence
`mvn test` -> exit code 0, BUILD SUCCESS, Tests run: 322, Failures: 0, Errors: 0, Skipped: 0 (310 baseline plus 12 new; 104 Playwright browser tests included). Executed 2026-12-18 on Java 26.0.2, Maven 3.10.2. No CI link is available.

### Known Limitations
- Behaviour change for hex, plus-signed and padded ids (now 400); approved at Gate 2.
- Whether each new test would have failed before the change was determined by analysis, not by running against old code.
- Trailing-slash ids still return 404 and are not tested.
- No separate failsafe/verify phase, no repeat-run determinism check, no CI.
- Root documents were replaced with this run's content (earlier content stays in git history).
- Out of scope: UI changes, wrong Content-Type (stays 400), README.

### Reviewer Checklist
- [ ] Requirements satisfied
- [ ] Architecture followed
- [ ] Security reviewed
- [ ] Error handling reviewed
- [ ] Tests executed
- [ ] Code review approved
- [ ] Known limitations documented

🤖 Generated with [Claude Code](https://claude.com/claude-code)

## Gate 3 status
Pending. Before any write the user must confirm account, repository, source and base branch, file list, full git diff, verification results, changelog and the PR description above. No push and no PR until then.
