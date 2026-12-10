---
run_id: "20261210-140013"
stage: pr-package
agent: verifier-release
status: prepared_not_published
gate3: pending
created: "2026-12-10"
---

# PR Package (prepared only, nothing pushed)

Preparing this package does not authorize publishing it. Nothing was staged, committed, pushed or opened. Gate 3 needs explicit user authorization.

## Gate 3 information (read-only facts)

| Item | Value |
|---|---|
| GitHub account (authenticated `gh`) | `ShabanaPotla` (github.com, keyring, scopes gist, read:org, repo, workflow; token not shown) |
| Git user | `ShabanaPotla` |
| Remote | `origin` = `https://github.com/ShabanaPotla/Notes-Application.git` (fetch and push) |
| Current branch | `rerun` (in sync with `origin/rerun`) |
| Default branch | `main` (at 2b63583) |
| Existing PRs | #1 `docs: SDLC run 20261201-133702 ...` from `rerun`, OPEN. #2 (ENH-003 plan) CLOSED. |
| Proposed new branch | `feature/spring-boot-rebuild-20261210-140013`, cut from the current `rerun` HEAD (2bd7992) |
| Proposed PR target | to be chosen by the user: `main` (also brings in the 2 commits of open PR #1) or `rerun` (stacked on PR #1) |
| Working tree | 34 deleted, 20 modified, 43 untracked paths; nothing staged |

Decision for the user: the target branch (see above), and whether `scripts/smoke-test.ps1` and the run artifacts go in this PR (proposed: yes).

## Summary

This change rebuilds the Notes Application on Spring Boot 4.2.0 (Spring MVC, Bean Validation, JdbcClient, H2) in controller, service and repository layers. It implements REQ-001 to REQ-013 and BR-001 to BR-008 from the approved requirements, including title and description validation (100 and 1000 characters, HTTP 400), 404 handling, delete confirmation, and persistence to `./data/notes-v2`. The previous JDK `HttpServer` implementation and its tests are removed. 240 automated tests, including Playwright browser tests in four browsers, and a packaging smoke test passed.

## Changes Made

Proposed commits, in order. Note that commit 1 alone does not compile; if each commit must build, squash commits 1 to 4.

1. `refactor: remove the JDK HttpServer implementation and its tests` (34 deleted files)
   - `src/main/java/org/example/Main.java`, `notes/config/AppConfig.java`
   - `notes/model/{ConflictException,CreateResult,NotFoundException,NoteInput,ServiceBusyException}.java`
   - `notes/persistence/{Database,PayloadHash,PersistenceException}.java`
   - `notes/validation/{NoteValidator,ValidationException}.java`
   - `notes/web/{ErrorMapper,Json,MalformedRequestException,NotesApiHandler,NotesServer,RequestGuard,RequestRejectedException,SecurityHeaders,StaticResourceHandler}.java`
   - old tests: `NotesApplicationTest`, `TestClock`, `AppConfigTest`, `DatabaseTest`, `JdbcNoteRepositoryIdempotencyTest`, `NoteValidatorTest`, `ErrorMapperTest`, `IdempotencyConcurrencyTest`, `JsonTest`, web `NotesApiIntegrationTest`, `RequestGuardTest`, `StaticResourceHandlerTest`, `TestApp`
2. `build: move to Spring Boot 4.2.0 and add Playwright 1.65.1 for tests` (`pom.xml`): parent `spring-boot-starter-parent` 4.2.0; starters webmvc, validation, jdbc; test starters webmvc-test, jdbc-test; Playwright test scope; `spring-boot-maven-plugin`; explicit junit 5.14.4 and compiler/surefire versions removed. Java release 26, H2 2.5.252 and Gson 2.15.0 kept. Approved at Gate 2.
3. `feat: Spring Boot notes API and UI` (production code)
   - Modified: `NotesApplication`, `model/Note`, `persistence/{NoteRepository,JdbcNoteRepository}`, `service/NoteService`, `web/NoteRequest`, `static/{index.html,app.js,style.css}`
   - New: `service/NoteNotFoundException`, `validation/{NonBlankText,NonBlankTextValidator}`, `web/{NoteController,ApiError,GlobalExceptionHandler,JsonConfig,LocalRequestFilter}`, `resources/{application.properties,schema.sql}`, `static/favicon.svg`
4. `test: unit, integration, filter, strict JSON, timing and Playwright browser tests; smoke script`
   - Modified: `PersistenceRestartTest`, `JdbcNoteRepositoryTest`, `FakeNoteRepository`, `NoteServiceTest`
   - New: `ContextLoadsTest`, `NotesApiIntegrationTest`, `PackageStructureTest`, `PerformanceTest`, `StaticUiGuardTest`, `TestIsolationTest`, `browser/*` (8 classes), `web/{FilterRandomPortTest,GlobalExceptionHandlerTest,LocalMockMvcConfig,LocalRequestFilterTest,NoteControllerTest,NoteRequestValidationTest,StrictJsonTest}`, `src/test/resources/application.properties`, `scripts/smoke-test.ps1`
5. `docs: requirements, architecture, design review, plan, README, CHANGELOG and run 20261210-140013 artifacts`
   - `requirements.md`, `architecture.md`, `design-review.md`, `impl-plan.md`, `README.md`, `CHANGELOG.md`, `docs/runs/20261210-140013/*` (01 to 09 and `state.json`)

Commit message footer (per session rules): `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`

Do NOT stage: `docs/codemie/` (5 untracked analytics JSON files, unrelated), `data/`, `target/`, any `.env` or `.mcp.json`. Stage by explicit path, never `git add .` or `git add -A`.

### Git diff stat (tracked files; untracked files add to this)

```
54 files changed, 2115 insertions(+), 4513 deletions(-)
 pom.xml 44; CHANGELOG.md 31; README.md 151; architecture.md 705; design-review.md 330;
 impl-plan.md 607; requirements.md 290 (lines changed)
 src/main: 25 files deleted or reduced; NotesApplication, Note, NoteRepository, JdbcNoteRepository,
 NoteService, NoteRequest, app.js, index.html, style.css modified
 src/test: 20 old test files deleted; PersistenceRestartTest, JdbcNoteRepositoryTest,
 FakeNoteRepository, NoteServiceTest modified
```

(Full per-file stat: `git diff --stat`; new files appear only after staging.)

## CHANGELOG entry

Already present in `CHANGELOG.md` under `## [Unreleased] - Spring Boot rebuild, run 20261210-140013`, with Changed, Added and Notes sections. The verifier corrected one stale number (232 to 240 tests, 56 browser tests). It is not repeated here to avoid drift.

## Test Evidence

Executed by the verifier on 2026-12-10, Windows 11, JDK 26.0.2, Maven 3.10.2.

```
> mvn -B clean test
Tests run: 240, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS   Total time: 53.160 s   exit code 0

BROWSER-REPORT run name=chromium required=true  version=159.0.8154.6   playwright=1.65.1
BROWSER-REPORT run name=firefox  required=true  version=159.0          playwright=1.65.1
BROWSER-REPORT run name=msedge   required=false version=158.0.4370.61  playwright=1.65.1
BROWSER-REPORT run name=chrome   required=false version=158.0.8127.108 playwright=1.65.1

PERFORMANCE timings (ms) with 1000 seeded notes: {create=7, list(1001)=8, view=9, update=3, delete=2}

> powershell -NoProfile -ExecutionPolicy Bypass -File scripts/smoke-test.ps1
checks run: 24, failed: 0     exit code 0

> mvn -B dependency:tree     exit code 0
spring-boot 4.2.0, h2 2.5.252 (runtime), gson 2.15.0, junit-jupiter 6.1.3 (test), playwright 1.65.1 (test)
no JUnit 5.14.4
```

`./data/notebook*` hashes are identical before and after. Details, per-class counts and the requirement-to-test matrix: `docs/runs/20261210-140013/08-verification.md`. There is no CI link; nothing has been pushed.

## Known Limitations

- R-01: Spring Boot 4.2.0 on JDK 26 is not officially confirmed by the Spring project; verified only on JDK 26.0.2 here.
- Gson 2.15.0 is unused (removal candidate, needs approval).
- Notes saved by the previous build are not migrated and not shown (new DB `./data/notes-v2`; old files untouched).
- `PerformanceTest` asserts wall-clock time (2000 ms limit, 1 to 9 ms measured).
- Open Minor review items: F-04 (wall-clock test), F-05 (Gson, duplicated test HTTP helpers), F-06 (CSP has no `base-uri` or `form-action`).
- REQ-008 (usability) and REQ-011 (modularity) are qualitative: reviewed, not tested.
- Chromium and Firefox are Playwright builds; Edge 158 and Chrome 158 are installed versions, not confirmed as latest stable.
- Not done: manual UI test (by decision), dependency vulnerability scan, non-Windows runs, repeated-run flakiness check.
- Not Found: view, update and delete of a missing note return 404 and are tested; there is no test of a hostile Host header over a real socket (covered under MockMvc only).
- Behaviour changes users will see: description limit 1000 (was 2000); 415 reported as 400; timestamps, `Idempotency-Key` and 409 are gone; `notebook.port` and `notebook.db.path` replaced by `server.port` and `spring.datasource.url`.
- PR #1 (run 20261201-133702) is still open; the choice of target branch affects whether its commits are included.

## Reviewer Checklist

- [ ] Requirements satisfied
- [ ] Architecture followed
- [ ] Security reviewed
- [ ] Error handling reviewed
- [ ] Tests executed
- [ ] Code review approved
- [ ] Known limitations documented

(Verifier assessment, for the reviewer to confirm: requirements satisfied per matrix, architecture followed per code review section 7, security reviewed at code review with no blocking items, error handling covered by 17 handler tests, tests executed as above, code review approve-with-conditions with conditions met, limitations listed above.)

## Complete PR description (proposed)

Title: `Rebuild Notes Application on Spring Boot 4.2.0 (run 20261210-140013)`

```
## Summary
Rebuilds the Notes Application on Spring Boot 4.2.0 (Spring MVC, Bean Validation,
JdbcClient, H2) in controller, service and repository layers. Implements REQ-001 to
REQ-013 and BR-001 to BR-008: create, list, view, update and delete notes with title
(max 100) and description (max 1000), HTTP 400 for invalid input, HTTP 404 for missing
notes, delete confirmation, persistence in ./data/notes-v2. The old JDK HttpServer
implementation and its tests are removed (kept in git history).

## Changes Made
- pom.xml: Spring Boot 4.2.0 parent, webmvc/validation/jdbc starters, test starters,
  Playwright 1.65.1 (test scope), spring-boot-maven-plugin. Java release 26, H2 2.5.252
  and Gson 2.15.0 unchanged. Explicit JUnit 5.14.4, compiler and surefire versions removed
  (JUnit 6.1.3 from Boot).
- New web layer: NoteController, GlobalExceptionHandler (single ApiError shape),
  LocalRequestFilter (Host/Origin check, CSP, nosniff, no-store), JsonConfig (strict JSON).
- Service, repository and validation rewritten; schema.sql with CHECK constraints.
- UI (index.html, app.js, style.css, favicon.svg) rewritten; failed delete keeps the
  detail panel and edit form.
- 240 automated tests, including Playwright tests in Chromium, Firefox, Edge and Chrome,
  and scripts/smoke-test.ps1 (jar run, restart persistence, port in use, spring-boot:run).
- Docs: README, CHANGELOG, requirements, architecture, design review, plan and run artifacts
  in docs/runs/20261210-140013/.

## Test Evidence
- mvn -B clean test: exit 0, Tests run: 240, Failures: 0, Errors: 0, Skipped: 0.
- Browsers run: chromium 159.0.8154.6, firefox 159.0 (Playwright builds), msedge 158.0.4370.61,
  chrome 158.0.8127.108; none skipped.
- scripts/smoke-test.ps1: exit 0, 24 checks, 0 failed.
- Timing with 1000 notes: create 7, list 8, view 9, update 3, delete 2 ms (limit 2000 ms).
- Dependency tree matches the approved set. ./data/notebook* untouched.
- Full report: docs/runs/20261210-140013/08-verification.md. No CI run yet.

## Known Limitations
- Spring Boot 4.2.0 on JDK 26 is not officially confirmed (verified on 26.0.2 only).
- Gson is declared but unused.
- Notes from the previous build are not migrated (new DB file ./data/notes-v2).
- Wall-clock timing assertion; minor review items F-04 to F-06 open.
- Usability (REQ-008) and modularity (REQ-011) were reviewed, not tested.
- No dependency vulnerability scan; Windows only.

## Breaking changes
- Description limit is 1000 (was 2000); no timestamps, Idempotency-Key or 409.
- Properties notebook.port and notebook.db.path replaced by server.port and
  spring.datasource.url.

## Reviewer Checklist
- [ ] Requirements satisfied
- [ ] Architecture followed
- [ ] Security reviewed
- [ ] Error handling reviewed
- [ ] Tests executed
- [ ] Code review approved
- [ ] Known limitations documented

🤖 Generated with [Claude Code](https://claude.com/claude-code)
```

## What Gate 3 needs from the user

1. Confirm the GitHub account `ShabanaPotla`, repository `ShabanaPotla/Notes-Application`.
2. Choose the PR target (`main` or `rerun`) and approve the new branch name.
3. Approve the 5-commit split (or squash), and the exact file list above (excluding `docs/codemie/`).
4. Review the git diff (`git diff` plus the new files) and the PR description.
5. Give explicit authorization to commit, push and create the PR. Merge needs a separate approval.
