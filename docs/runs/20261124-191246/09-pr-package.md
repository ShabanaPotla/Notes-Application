---
run_id: "20261124-191246"
stage: release
agent: verifier-release
status: draft
inputs:
  - README.md
  - CHANGELOG.md
  - private review records (kept in this folder, not published)
iteration: 4
created: "2026-11-26"
updated: "2026-11-27"
---

# Pull Request Package: Notes Application (private review record)

Status: **DRAFT. Not published.** Nothing has been staged, committed, pushed or opened as a pull request. GitHub write authorization (Gate 3) has not been given.

Overall verification status: **PARTIALLY_PASSED.** The application is not described as fully verified or production-ready.

This file is a private review record and stays in the excluded `docs/` folder. **Only section 8 (the proposed PR description) is written for publication.** The approved `README.md` and `CHANGELOG.md` are the source of truth for the facts below.

## 1. Release scope

Scope: **Notes Application only**, 51 files (30 application files, 17 test files, 2 build and ignore files, 2 documentation files).

**Include: the exact 51 paths**

Application source and static page (30):

```
src/main/java/org/example/Main.java
src/main/java/org/example/notes/NotesApplication.java
src/main/java/org/example/notes/config/AppConfig.java
src/main/java/org/example/notes/model/ConflictException.java
src/main/java/org/example/notes/model/CreateResult.java
src/main/java/org/example/notes/model/NotFoundException.java
src/main/java/org/example/notes/model/Note.java
src/main/java/org/example/notes/model/NoteInput.java
src/main/java/org/example/notes/model/ServiceBusyException.java
src/main/java/org/example/notes/persistence/Database.java
src/main/java/org/example/notes/persistence/JdbcNoteRepository.java
src/main/java/org/example/notes/persistence/NoteRepository.java
src/main/java/org/example/notes/persistence/PayloadHash.java
src/main/java/org/example/notes/persistence/PersistenceException.java
src/main/java/org/example/notes/service/NoteService.java
src/main/java/org/example/notes/validation/NoteValidator.java
src/main/java/org/example/notes/validation/ValidationException.java
src/main/java/org/example/notes/web/ErrorMapper.java
src/main/java/org/example/notes/web/Json.java
src/main/java/org/example/notes/web/MalformedRequestException.java
src/main/java/org/example/notes/web/NoteRequest.java
src/main/java/org/example/notes/web/NotesApiHandler.java
src/main/java/org/example/notes/web/NotesServer.java
src/main/java/org/example/notes/web/RequestGuard.java
src/main/java/org/example/notes/web/RequestRejectedException.java
src/main/java/org/example/notes/web/SecurityHeaders.java
src/main/java/org/example/notes/web/StaticResourceHandler.java
src/main/resources/static/app.js
src/main/resources/static/index.html
src/main/resources/static/style.css
```

Tests (17):

```
src/test/java/org/example/notes/NotesApplicationTest.java
src/test/java/org/example/notes/PersistenceRestartTest.java
src/test/java/org/example/notes/TestClock.java
src/test/java/org/example/notes/config/AppConfigTest.java
src/test/java/org/example/notes/persistence/DatabaseTest.java
src/test/java/org/example/notes/persistence/JdbcNoteRepositoryIdempotencyTest.java
src/test/java/org/example/notes/persistence/JdbcNoteRepositoryTest.java
src/test/java/org/example/notes/service/FakeNoteRepository.java
src/test/java/org/example/notes/service/NoteServiceTest.java
src/test/java/org/example/notes/validation/NoteValidatorTest.java
src/test/java/org/example/notes/web/ErrorMapperTest.java
src/test/java/org/example/notes/web/IdempotencyConcurrencyTest.java
src/test/java/org/example/notes/web/JsonTest.java
src/test/java/org/example/notes/web/NotesApiIntegrationTest.java
src/test/java/org/example/notes/web/RequestGuardTest.java
src/test/java/org/example/notes/web/StaticResourceHandlerTest.java
src/test/java/org/example/notes/web/TestApp.java
```

Build and ignore rules (2), both unchanged by this step:

```
pom.xml
.gitignore
```

Documentation (2), both approved:

```
README.md
CHANGELOG.md
```

**Exclude.** Everything not on the include list. Excluded files must not be staged regardless of their ignore status; only the explicit 51-path allowlist above may be used. Some excluded paths are ignored by `.gitignore` (`data/`, `target/`, `.idea/`, and files matching entries such as `*.jar`, `*.mv.db`, `*.trace.db` and `.mcp.json`). The others are not ignored (for example `docs/`, most of `.claude/`, `.mcp.json.example`, `CLAUDE.md` and the four pipeline documents):

| Category | Paths |
|---|---|
| The whole `docs/` directory | `docs/` and everything under it, including run history, templates, private analytics data and the preserved copy of the previous README |
| Framework and tooling files | `.claude/`, `.codemie/`, `.mcp.json.example`, `CLAUDE.md` |
| Pipeline documents | `requirements.md`, `architecture.md`, `design-review.md`, `impl-plan.md` |
| Local data | `data/` (your notes) |
| Generated files and IDE settings | `target/` (including its build jars), `.idea/` |

**Staging rule:** wildcard staging (`git add .`, `git add -A`, `git add docs/`) can include excluded files that are not ignored. Any commit must add only the 51 paths above, explicitly and by name.

## 2. Summary

A single-user, local notes application: create, list, view, edit and delete notes, each with a title and a description. Notes are stored in a local H2 database file. It is written in plain Java with a plain HTML, CSS and JavaScript page and uses only the JDK's built-in HTTP server. The automated test suite passes; manual browser checks were done in Chrome only and some checks remain incomplete, so verification is PARTIALLY_PASSED.

## 3. Changes

Counts are from the working tree; there are no commits to diff against.

| Area | Files | What |
|---|---|---|
| Application | 27 Java files (about 1,464 lines) | Layered code: config, model, validation, persistence, service and web packages, plus the application wiring and `Main` |
| Page | 3 files (561 lines) | `index.html`, `style.css`, `app.js`; no frontend framework, text-only rendering |
| Tests | 17 Java files (about 2,190 lines) | 14 test classes plus 3 helpers |
| Build | `pom.xml` | Java release 26, H2 2.5.252 (runtime), Gson 2.15.0, JUnit Jupiter 5.14.4 (test), `maven-compiler-plugin` 3.15.0, `maven-surefire-plugin` 3.5.4 |
| Ignore rules | `.gitignore` | `/data/`, `*.mv.db`, `*.trace.db` |
| Documentation | `README.md`, `CHANGELOG.md` | Build, run, configure and test instructions; change history |

Features: validation on create and update (required fields, 100 and 2000 character limits, a message per invalid field, invalid input never saved); duplicate protection for create through an idempotency key (replay returns 200, a key reused with different content returns 409); persistence in a local H2 file database (default `./data/notebook`); a JSON API under `/api/notes`; configuration through the `notebook.port` and `notebook.db.path` system properties.

## 4. Test evidence

Each result is kept separate; nothing is combined into a single "passed" claim.

| Check | Command or method | Date | Result |
|---|---|---|---|
| Automated tests | `mvn -B test` (the IntelliJ-bundled Maven 3.9.16), project root | 2026-11-26 15:17 | exit 0; **190 passed, 0 failures, 0 errors, 0 skipped**; BUILD SUCCESS |
| Concurrency loop | `mvn -B test -Dtest=IdempotencyConcurrencyTest`, 10 separate runs | 2026-11-26 | **10 out of 10 passed** (2 tests each) |
| Manual checks, Chrome | confirmed by the maintainer; not re-run | 2026-11-25/26 | **15 passed, 1 skipped, 2 partially completed** |
| Manual checks, Edge and Firefox | none | n/a | **Not tested** |
| Additional start check (not part of the suite) | `java -cp target/classes;<jars> org.example.Main`, default port 8080, temporary database | 2026-11-26 15:39 | `GET /`, `/app.js`, `/style.css`, `/api/notes` all returned 200; stopped with a console interrupt |

190 tests per class: AppConfigTest 12, NotesApplicationTest 2, DatabaseTest 7, JdbcNoteRepositoryIdempotencyTest 9, JdbcNoteRepositoryTest 11, PersistenceRestartTest 1, NoteServiceTest 9, NoteValidatorTest 17, ErrorMapperTest 5, IdempotencyConcurrencyTest 2, JsonTest 38, NotesApiIntegrationTest 46, RequestGuardTest 18, StaticResourceHandlerTest 13. ERROR/SEVERE lines in the test output come from tests that deliberately trigger the 500 path.

## 5. Verification status and unverified items

Overall status: **PARTIALLY_PASSED.** The automated suite passes, but manual and cross-browser checks are incomplete.

Of the Chrome checklist, 1 check was skipped (a retried create with changed content, through the page) and 2 were partial (stopping the application with Ctrl+C, and starting a second instance).

Not verified:

- starting through the IDE interface and with the default database path
- starting on Linux or macOS
- execution of the JVM shutdown hook on exit (Ctrl+C ended the process and the notes were present after the next start, but the hook writes no log line)
- the page's behaviour when a retried create arrives with changed content (the API-level tests cover the 409 response)
- an HTTP port-already-in-use failure in a manual run (a second instance failed on the database file lock instead)
- the effect of the 30-second HTTP timeouts
- measured response times against the 2-second target (all five operations were observed under 2 seconds in Chrome without timing them)
- a dependency vulnerability scan (no approved tool) and code coverage (not configured)

The manual Chrome results are not tied to a recorded startup command; the application code is unchanged.

## 6. Known limitations and risks

Known limitations:

- A late retry of a create after the note was deleted can recreate the note.
- With two browser tabs, the last save wins.
- Any local program can use the API and read the unencrypted database file.
- `localhost` may try the IPv6 address first, which can add a short delay on the first request.
- There are no automated browser tests.
- Idempotency keys are never cleaned up, and note ids may have gaps.
- Unknown paths under `/api/notes` answer "Note not found."; a database lock timeout on update or delete returns a generic 500 error; control characters other than NUL and unpaired surrogates are accepted in text.
- After a failed update because the note no longer exists, the form stays in edit mode until Cancel is chosen, and choosing Edit replaces an unsaved draft without a warning.
- No test checks that the database is closed when stopping the server throws an exception.

Risks:

- Data exposure: the server has no authentication and the database file is unencrypted; the server listens on `127.0.0.1` only.
- The 30-second HTTP timeouts use JDK-internal properties whose effect on a stalled client is unverified.
- Verification is partial (section 5); publishing the change as fully verified would be inaccurate.

## 7. Security notes

- The server listens on `127.0.0.1` only. It checks the Host header on every request, and the Origin header and media type on writes. Request bodies are capped at 32 KB.
- There is no authentication: any local program can call the API. Do not expose the port to a network.
- The H2 database file is not encrypted and is opened without a password.
- Responses carry a Content-Security-Policy, `nosniff` and `no-store` headers; the page shows note text as plain text only; SQL is parameterized; unexpected errors return a generic 500 response.
- No credentials, tokens or environment files are part of the release. A search of the project for secret-like patterns found no match. No security scanner was run.

## 8. Proposed PR description

The only section intended for publication; not published.

**Title (proposal):** Add Notes application: create, list, view, edit, delete with H2 storage

**Summary**

Adds a single-user, local Notes application. Notes have a title and a description and are stored in a local H2 file database. A plain HTML, CSS and JavaScript page talks to a small JSON API served by the JDK's built-in HTTP server. There is no web framework and no external service.

**What is included**

- Application code (config, model, validation, persistence, service and web packages) and the static page.
- Create, list, view, edit and delete, with a confirmation before delete and an empty-list message.
- Validation on create and update: both fields are required, empty or whitespace-only values are rejected, the title is limited to 100 and the description to 2000 characters, each invalid field gets its own message, and nothing invalid is saved.
- Duplicate protection for create through an idempotency key: a replay returns 200, a key reused with different content returns 409.
- A server that listens on 127.0.0.1 only, with Host, Origin and media-type checks, a 32 KB request-size cap, a Content-Security-Policy and generic error responses.
- Settings through two system properties: `notebook.port` (default 8080) and `notebook.db.path` (default `./data/notebook`).
- A 190-test JUnit 5 suite, `pom.xml` (Java release 26, H2 2.5.252, Gson 2.15.0, JUnit Jupiter 5.14.4, `maven-compiler-plugin` 3.15.0, `maven-surefire-plugin` 3.5.4), `.gitignore` entries for local database files, `README.md` and `CHANGELOG.md`.

**How to run**

Prerequisites: JDK 26 and Maven. In an IDE such as IntelliJ IDEA, import the Maven project, run the class `org.example.Main` and open `http://localhost:8080/`. The port and the database location can be changed with the `notebook.port` and `notebook.db.path` system properties. Run the tests with `mvn -B test`.

**Test results**

- Automated tests: 190 passed, 0 failures, 0 errors, 0 skipped (`mvn -B test`, 2026-11-26).
- Concurrency loop: 10 out of 10 passed.
- Manual Chrome checks: 15 passed, 1 skipped, 2 partially completed.
- Edge and Firefox: not tested.

**Verification status: PARTIALLY_PASSED**

The automated suite passes, but manual and cross-browser checks are incomplete. Not verified:

- starting through the IDE interface and with the default database path
- starting on Linux or macOS
- execution of the JVM shutdown hook on exit
- the page's behaviour when a retried create arrives with changed content
- an HTTP port-already-in-use failure in a manual run
- the effect of the 30-second HTTP timeouts
- measured response times against the 2-second target

This change is not described as fully verified or production-ready.

**Known limitations and risks**

- There is no authentication and the database file is not encrypted; the server listens on 127.0.0.1 only, and the port should not be exposed to a network.
- A late retry of a create after the note was deleted can recreate the note; with two tabs the last save wins.
- `localhost` may try the IPv6 address first, which can add a short delay on the first request.
- There are no automated browser tests; idempotency keys are never cleaned up and note ids may have gaps.
- Unknown `/api/notes` paths answer "Note not found."; a database lock timeout on update or delete returns a generic 500 error; some control characters are accepted in text.
- After a failed update because the note no longer exists, the form stays in edit mode until Cancel is chosen, and Edit replaces an unsaved draft without a warning.
- No test checks that the database is closed when stopping the server throws an exception.

## 9. Reviewer checklist

- [ ] Requirements satisfied: partially; automated evidence for the API and service levels, manual evidence in Chrome only (section 5).
- [ ] Architecture followed: yes, per the completed code review.
- [ ] Security reviewed: yes, per the code review (no defect found); no scanner was run (section 7).
- [ ] Error handling reviewed: yes, per the code review.
- [ ] Tests executed: yes, 190 of 190 passed, plus the 10 of 10 concurrency loop (section 4).
- [ ] Code review approved: yes, after two review passes.
- [ ] Verification completed: **no**; the status is PARTIALLY_PASSED (section 5).
- [ ] Known limitations documented: yes, sections 5 and 6, `README.md` and `CHANGELOG.md`.

## 10. GitHub target and authorization

Nothing in this section is final, and GitHub was not contacted. **GitHub write authorization has not been given.**

- Account: unconfirmed; to be provided by the user at Gate 3 (a local `origin` remote is configured and has not been verified)
- Repository: unconfirmed; to be provided by the user at Gate 3
- Source branch: not created and not decided
- Target branch: not decided (the local `main` branch has no commits, and the remote's state is unknown)
- Commit hash: none exists
- PR link: none exists
- Push authorized: No
- PR creation authorized: No
- User approval reference: none (Gate 3 not given)

## 11. Open items before publication

| ID | Item | Needed from |
|---|---|---|
| B1 | Gate 3 is not authorized. Nothing may be pushed or opened until the user authorizes the exact account, repository, branch, file list, diff, verification results, changelog and PR description. | User |
| B2 | The repository has no commits: there is no base branch and no diff. The user must decide the first-commit and branching approach and confirm the remote's state. | User |
| B3 | Git commit identity (`user.name`, `user.email`) is not configured. | User |
| B4 | Verification is PARTIALLY_PASSED. The user must accept the unverified items in section 5 at Gate 3, and the PR must not describe the work as fully verified. | User |
| B5 | Staging must use only the explicit 51-path list in section 1; wildcard staging can include excluded files that are not ignored. | Whoever stages |

Separate documentation issue (not a publication blocker): the run-state file `state.json` has not been updated since the scope decision. See section 12.

## 12. Consistency check (2026-11-27)

| Item | This package says | Source | Consistent |
|---|---|---|---|
| Automated tests | 190 passed, 0 failures, 0 errors, 0 skipped | `README.md`, `CHANGELOG.md` | Yes |
| Concurrency loop | 10 out of 10 passed | `CHANGELOG.md` | Yes |
| Manual checks | Chrome: 15 passed, 1 skipped, 2 partial; Edge and Firefox not tested | `README.md`, `CHANGELOG.md` | Yes |
| Overall status | PARTIALLY_PASSED | `README.md`, `CHANGELOG.md` | Yes |
| Dependency set | H2 2.5.252, Gson 2.15.0, JUnit 5.14.4, compiler plugin 3.15.0, surefire plugin 3.5.4, release 26 | `pom.xml` and the IDE import, inspected on 2026-11-26 (a snapshot, not a guarantee about future state) | Yes, as of that snapshot |
| Known limitations and unverified items | as in sections 5 and 6 | `README.md`, `CHANGELOG.md` | Yes |
| Scope | 51 files, Notes Application only | user decision of 2026-11-26 | Yes |
| Run-state file (`state.json`) | it has not been updated; its release-blocker entry predates the scope decision | not changed by this document | **Not consistent: a separate pending documentation consistency issue** |
| Commit hash, branch, PR link, repository, approval | none stated | none exist | Yes |
