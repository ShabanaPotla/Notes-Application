---
run_id: "20261215-023242"
stage: pr-package
agent: verifier-release
status: proposed (Gate 3 not authorized; nothing pushed, branched, committed or created)
created: "2026-12-15"
---

# PR Package: run 20261215-023242

Preparing this package does not authorize publishing it. Gate 3 is **pending**.

## 1. GitHub target (read-only facts)

| Item | Value |
|---|---|
| GitHub account | ShabanaPotla (`gh auth status`: logged in, active, keyring, https) |
| Repository | https://github.com/ShabanaPotla/Notes-Application (remote `origin`) |
| Source branch (proposed, NOT created) | `feature/idempotent-create-title-only-list-20261215-023242` |
| Target branch | `main` |
| Current branch | `main`, HEAD d0a8e0e, working tree uncommitted |

## 2. Files changed (read-only `git status` and `git diff --stat`)

Modified, 18 files, 919 insertions, 153 deletions:

| File | Purpose |
|---|---|
| `src/main/java/org/example/notes/persistence/JdbcNoteRepository.java` (+61) | Idempotent insert, key lookup, 24 h purge |
| `src/main/java/org/example/notes/persistence/NoteRepository.java` (+6) | New repository methods |
| `src/main/java/org/example/notes/service/NoteService.java` (+32) | Keyed create, fingerprint, replay and conflict logic |
| `src/main/java/org/example/notes/web/NoteController.java` (+24) | `Idempotency-Key` header, 201/200 statuses |
| `src/main/java/org/example/notes/web/GlobalExceptionHandler.java` (+11) | 400 for bad key, 409 for key conflict |
| `src/main/resources/schema.sql` (+9) | Additive key table (`IF NOT EXISTS`) |
| `src/main/resources/static/app.js` (86 lines) | Per-submission key, `#status` region, title-only list, search removed |
| `src/main/resources/static/index.html` (3 lines) | Status region, search input removed |
| `src/main/resources/static/style.css` (45 lines) | Search styles removed |
| Tests: `NotesApiIntegrationTest`, `PersistenceRestartTest`, `StaticUiGuardTest`, `NotesUiBrowserTest`, `JdbcNoteRepositoryTest`, `FakeNoteRepository`, `NoteServiceTest`, `GlobalExceptionHandlerTest`, `NoteControllerTest` | Coverage for the above; 8 search browser executions removed per D-4 |

New (untracked) files:

- `src/main/java/org/example/notes/ClockConfig.java`
- `src/main/java/org/example/notes/persistence/IdempotentInsert.java`
- `src/main/java/org/example/notes/service/CreateResult.java`
- `src/main/java/org/example/notes/service/IdempotencyConflictException.java`
- `src/main/java/org/example/notes/web/InvalidIdempotencyKeyException.java`
- `docs/runs/20261215-023242/` (run artifacts 01 to 09 and state.json)

Not changed: `pom.xml`, Java release, dependencies, the `note` table, `Note`, request and response bodies.

Secrets check: no `.env`, `.mcp.json`, key or token in the change set. `data/` and `target/` are ignored by `.gitignore`. The only hit for "secret" is a test string asserting non-leakage.

## 3. Root documents: proposed updates (none made)

I modified no root document. A search of the root docs found no remaining mentions of the removed search box or paging. Proposed updates, to be made only after your decision:

| Document | Proposal |
|---|---|
| `CHANGELOG.md` | Add the entry in section 4. Its earlier "Changed" bullet says the `Idempotency-Key` header and 409 "are gone"; the new entry supersedes that. |
| `requirements.md` | The baseline (run 20261210-140013) has no requirement for duplicate prevention. Add one, or map this run's REQ-005 per Q-008 ("root documents updated only at release"). BR-008 (note has only title and description) stays true. |
| `architecture.md` | Lines 128 and 138 state idempotency was removed; update to describe the key table, `ClockConfig`, 201/200/409 and the `#status` region. |
| `design-review.md` | Line 82 refers to the removed idempotency table; add a pointer to this run's `04-design-review.md`. |
| `impl-plan.md` | Line 398 (P-06) says idempotency tests were intentionally removed; add a pointer or summary of this run's plan. |
| `README.md` | No search or idempotency mentions found; optional line on duplicate-safe create. |
| `static/app.js` (code, not a root doc) | Optional: fix the stale comment at line 156 (F-7). Not done by me. |

## 4. CHANGELOG entry proposal

```
## [Unreleased] - Duplicate-safe create and title-only list, run 20261215-023242

### Added
- Server-side duplicate protection for create: optional `Idempotency-Key` header
  (1 to 64 characters of A-Z a-z 0-9 _ -). Same key and same content returns the
  original note with 200; same key with different content returns 409; a malformed
  key returns 400; a first create returns 201. Keys are stored in a new table
  (created with IF NOT EXISTS), expire after 24 hours and are removed with their note.
- The web page sends one key per create submission and reuses it after a network or
  server failure, so a retried or double-submitted create does not add a second note.
- A `#status` region shows success messages for create, update and delete.
- Tests: 303 automated tests in total (including 80 Playwright browser executions).

### Changed
- The note list shows titles only; View and Edit show the description.
- The `Idempotency-Key` header and 409 response described as removed in the previous
  entry are reintroduced in a simpler form.

### Removed
- The client-side search box, its styles and its tests (user decision D-4).

### Notes
- `pom.xml` and dependencies are unchanged; gson remains declared but unused.
- Known limitations: see the pull request description.
```

## 5. Proposed PR description (complete)

**Title:** Add duplicate-safe note creation and title-only list (run 20261215-023242)

### Summary

This change makes note creation safe against double-clicks and retries by adding a server-side `Idempotency-Key` check (REQ-005, REQ-033), and adds a visible status message for create, update and delete. It also shows titles only in the list (View and Edit show the description) and removes the client-side search box, as decided at Gate 2. The Java release, `pom.xml` and dependencies are unchanged.

### Changes Made

- Persistence: new key table in `schema.sql`; `JdbcNoteRepository` inserts note and key in one transaction, resolves races through the primary-key violation, re-reads the winner and purges keys older than 24 h. New `IdempotentInsert`.
- Service: `NoteService.create(key, ...)` hashes title and description (SHA-256) to tell a replay (same content) from a conflict (different content). New `CreateResult`, `IdempotencyConflictException`, `ClockConfig`.
- Web: `NoteController` reads `Idempotency-Key` after body validation (201 first create, 200 replay). `GlobalExceptionHandler` maps a bad key to 400 and a conflict to 409 in the existing error shape. New `InvalidIdempotencyKeyException`.
- UI: `app.js`, `index.html` and `style.css` add the `#status` region and per-submission key, switch the list to titles and remove search.
- Tests: new and updated unit, repository (including concurrency), controller, API, restart and browser tests.

### Test Evidence

Command: `mvn -B test` on Java 26.0.2, Maven 3.10.2, Spring Boot 4.2.0. Exit code 0.

```
[INFO] Tests run: 303, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  01:11 min
```

Includes `NotesApiIntegrationTest` 22, `PersistenceRestartTest` 4, `NotesUiBrowserTest` 80 (0 skipped), `JdbcNoteRepositoryTest` 24, `NoteServiceTest` 21, `NoteControllerTest` 24. The per-class table and requirement matrix are in `docs/runs/20261215-023242/08-verification.md`. Code review approved (`07-code-review.md`). No CI link available.

### Known Limitations

- Reloading the page loses the client-side key; a resubmit after a reload can create a second note. A 409 on edited content may also leave two notes if the user resubmits it as new.
- Deleting a note frees its key; replaying that key afterwards creates a new note.
- The keyed create is not covered by the performance test (REQ-030 partial); REQ-029 and REQ-032 are qualitative.
- Optional review findings not applied: NUL ambiguity in the fingerprint (F-1), purge without index (F-3), untested double-lost-race path (F-5), stale comment in `app.js` (F-7).
- Browser matrix: 80 executions passed, none skipped; branded Edge, Chrome and Firefox are not separately confirmed (Playwright-bundled engines).
- Java 26 with Spring Boot 4.2.0 is not officially confirmed as supported; build and tests pass on JDK 26.0.2.
- Out of scope: timestamps, paging, search, gson removal, root document updates.

### Reviewer Checklist

- [ ] Requirements satisfied
- [ ] Architecture followed
- [ ] Security reviewed
- [ ] Error handling reviewed
- [ ] Tests executed
- [ ] Code review approved
- [ ] Known limitations documented

🤖 Generated with [Claude Code](https://claude.com/claude-code)

## 6. Commit message proposal (not committed)

```
Add duplicate-safe note creation and title-only list (REQ-005, REQ-033)

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```

## 7. Gate 3 status

User decisions (2026-12-15, relayed by the coordinator):
- Push to a new branch. The user wrote "claude project"; git branch names cannot contain spaces, so the branch is `claude-project` (source). Target for any future PR remains `main`.
- Update the root documents and CHANGELOG.md in the same commit: done in the working tree (uncommitted): `CHANGELOG.md`, `architecture.md`, `design-review.md`, `impl-plan.md`, `requirements.md`.
- Fix the stale comment in `src/main/resources/static/app.js` (F-7): done, comment text only.
- Include `docs/runs/20261215-023242/` in the commit: yes.
- Pull request: NO, not at this time. Section 5 (PR description) is kept for later use; the proposed branch name in section 1 is superseded by `claude-project`.

Remaining: the main session shows the final diff, then performs git add, commit and push to `claude-project`. The verifier-release and orchestrator agents performed no git add, commit, branch, push or PR. Test evidence: the app.js change is comment-only, so `mvn -B test` was not re-run; the verified result (303 tests, 0 failures, 0 skipped, exit 0) was taken before the comment and documentation edits.
