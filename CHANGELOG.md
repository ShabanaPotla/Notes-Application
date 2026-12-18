# Changelog

All notable changes to the Notes Application are recorded here.

## [Unreleased] - Rebuild against REQ-001..REQ-034, run 20261218-115807

### Added
- Rebuilt Notes application (create, view, update, delete, validation, H2 persistence)
  traced to REQ-001..REQ-034, with a rebuilt single-page UI.
- `model/NoteSummary` record `(id, title)`: the list returns titles only, newest first.
- Mandatory `Idempotency-Key` header on create (1 to 64 characters of A-Z a-z 0-9 _ -).
  A missing or malformed key returns 400. Same key and same content returns the stored
  note with 200; same key with different content returns 409; a first create returns 201
  with a `Location` header.
- Edit pre-fill guard: the form is locked until the note loads, and a stale response is ignored.
- Accessible names for list buttons ("View note: <title>", "Edit note: ...", "Delete note: ...").
- Server error logging by exception class name only (no note text, no SQL, no messages).
- Tests: 256 non-browser tests and 112 Playwright browser executions (Chromium engine,
  Firefox, Edge channel, Chrome channel); performance test for REQ-030.

### Changed
- Request fingerprint encoding changed (D-17). A create retried with a key issued by the
  previous version returns 409 instead of a 200 replay (R-12).
- Unsupported content type returns 415 (was 400) (D-9).
- JSON coercion is loose: `{"title": 123}` is stored as the text "123" (still validated) (D-8).
- Values made only of invisible format or control characters (for example U+200B, U+FEFF,
  U+0000) are rejected as blank (D-16).
- Integrity violations that escape validation return 500 (D-15).
- `application.properties`, `schema.sql`, `LocalRequestFilter`: comments or Javadoc only.

### Removed
- `ClockConfig` and the 24-hour key purge; keys are now removed together with their note (D-5).
- `JsonConfig` (strict JSON coercion) and its test `StrictJsonTest` (D-8).
- The unkeyed create path (D-4).

### Notes
- `pom.xml`, Java release, dependencies and `data/` are unchanged; gson remains declared but unused.
- Known limitations: see the pull request description (CR-010, CR-011, CR-012, R-12, and others).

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


## [Unreleased] - Spring Boot rebuild, run 20261210-140013 (project version 1.0-SNAPSHOT)

Nothing has been released, tagged or published. The earlier JDK-server build described in the next section is replaced by this one.

### Changed

- The application is rebuilt on Spring Boot 4.2.0 (Spring MVC, Bean Validation, `JdbcClient`) in layers: controller, service, repository. The previous implementation (JDK `HttpServer`, idempotency keys, timestamps, conflict and busy handling) and its 17 test classes are removed; it stays in git history (commit 2b63583).
- `pom.xml`: `spring-boot-starter-parent` 4.2.0 as parent; starters `webmvc`, `validation`, `jdbc` and test starters `webmvc-test`, `jdbc-test`; `spring-boot-maven-plugin` declared; explicit `junit-jupiter` 5.14.4 removed (JUnit 6.1.3 comes with Spring Boot); the explicit compiler 3.15.0 and surefire 3.5.4 versions removed in favour of the parent-managed ones; Java release stays 26; H2 stays 2.5.252.
- Validation rules: description limit is now 1000 characters (was 2000); length is counted in UTF-16 code units (an emoji counts as 2); values are stored untrimmed; blank detection also rejects non-breaking-space-only and other Unicode space-only values. JSON numbers and booleans are rejected for title and description.
- A note now has only `id`, `title` and `description`. The `created_at` and `updated_at` fields, the `Idempotency-Key` header and the 409 response are gone.
- Every error uses one JSON shape (`status`, `error`, `message`, `fieldErrors`). A wrong `Content-Type` returns 400 (not 415).
- Run with `mvn spring-boot:run` or `java -jar target/NoteBook-1.0-SNAPSHOT.jar`; port and database use the standard Spring properties `server.port` and `spring.datasource.url`. The old `notebook.port` and `notebook.db.path` properties no longer exist.
- The database file is now `./data/notes-v2`. The old `./data/notebook` is not read, migrated or modified; notes saved by the previous build are not shown.

### Added

- `LocalRequestFilter`: accepts only the Host names `127.0.0.1` and `localhost` (list configurable through `notes.allowed-hosts`) on the real server port, rejects a foreign `Origin` on writes with a 400 `ApiError`, and sets `Content-Security-Policy`, `X-Content-Type-Options: nosniff` and (for `/api/**`) `Cache-Control: no-store`. Opening the page through another host name or a reverse proxy now returns 400.
- `favicon.svg`, so browsers that ask for a favicon do not get a 404 (which shows up as a console error).
- Tests: 240 automated tests (unit, repository, validation, web slice, filter, strict JSON, integration, restart, timing, guards, and 56 Playwright browser tests in headless Chromium, Firefox, Edge and Chrome); `scripts/smoke-test.ps1` for the packaging and run check.
- Test dependency: Playwright for Java 1.65.1 (test scope). The first test run downloads Playwright's Chromium and Firefox.

### Notes

- Gson 2.15.0 is still declared but unused (Jackson 3 is the JSON mapper). It is a removal candidate.
- Spring Boot 4.2.0 on JDK 26: official support is not confirmed by the Spring project; the build, the tests and the packaged run were verified on JDK 26.0.2. Mockito prints a warning that dynamic agent loading will be disallowed in a future JDK release.
- The Chromium and Firefox used by the tests are Playwright builds, not the branded latest stable Chrome and Firefox.

## [Previous build] - prepared 2026-11-26 (JDK HttpServer implementation, replaced by the section above)

First change set of the earlier build. Nothing was released, tagged or published.

**Verification status: PARTIALLY_PASSED.** The automated Maven test suite passes (190 tests), but some manual and cross-browser checks are incomplete. See "Verification status" below; this change set must not be described as fully verified.

### Added

- A single-user notes application that runs locally: create, list, view, edit and delete notes, each with a title and a description.
- Validation on create and update: title and description are required, empty and whitespace-only values are rejected, the title is limited to 100 and the description to 2000 Unicode characters. Each invalid field gets its own message, the entered values stay in the form for correction, and invalid input is never saved.
- Duplicate protection for create: a client-supplied idempotency key means a repeated submission (for example a double-click) creates one note. Replaying the same key and content returns 200; reusing a key with different content returns 409.
- Storage in a file-based H2 database, by default `./data/notebook`, so notes survive restarts.
- A browser page in plain HTML, CSS and JavaScript with no frontend framework: empty-list message, detail panel, edit form pre-filled with the current values, a confirmation dialog before delete, and success and error messages.
- A JSON API under `/api/notes` on the JDK's built-in HTTP server, with strict JSON parsing through Gson.
- Security controls: the server listens on 127.0.0.1 only; Host, Origin and media-type checks; a 32 KB request-size cap; a Content-Security-Policy, `nosniff` and `no-store` headers; text-only rendering in the page; parameterized SQL; and generic 500 responses that do not expose internals.
- Configuration through two system properties: `notebook.port` (default 8080) and `notebook.db.path` (default `./data/notebook`).
- A deterministic JUnit 5 test suite of 190 tests in 14 classes, covering normal behaviour, invalid input, missing fields, Not Found cases, duplicate and concurrent create, persistence across a restart, and the web layer.
- A README describing how to build, run, configure and test the application.

### Changed

- `pom.xml`: Java release 26 (replacing separate source and target settings), H2 2.5.252 (runtime), Gson 2.15.0, JUnit Jupiter 5.14.4 (test), `maven-compiler-plugin` 3.15.0 and `maven-surefire-plugin` 3.5.4.
- `src/main/java/org/example/Main.java`: the IDE template is replaced by the application entry point.
- `.gitignore`: added `/data/`, `*.mv.db` and `*.trace.db` so local database files are never committed.

### Fixed (during development, before this first change set)

- The startup message formatted the port with a locale grouping separator (`18,080`); it now prints the plain number.
- A startup failure did not log its cause; it now logs the exception class and message.
- On shutdown the database is closed even if stopping the server throws an exception.

### Security

- No credentials, tokens or environment files are part of this change. H2 is opened with the default local user and no password, and the database file is not encrypted.

### Verification status

Overall status: **PARTIALLY_PASSED**.

- **Automated tests (passed):** `mvn -B test` on 2026-11-26: exit 0, 190 tests, 0 failures, 0 errors, 0 skipped. A 10-run loop of the concurrency tests passed 10 of 10.
- **Manual browser checks (incomplete):** done in Chrome only and confirmed by the maintainer: 15 passed, 1 skipped, 2 partially completed. Edge and Firefox were not tested.
- **Not verified:**
  - starting through the IDE interface and with the default database path
  - starting on Linux or macOS
  - execution of the JVM shutdown hook on exit
  - the page's behaviour when a retried create arrives with changed content
  - an HTTP port-already-in-use failure in a manual run (a second instance failed on the database file lock instead)
  - the effect of the 30-second HTTP timeouts
  - measured response times against the 2-second target (the maintainer observed all five operations under 2 seconds in Chrome without timing them)

### Known limitations

- A late retry of a create after the note was deleted can recreate the note.
- With two browser tabs, the last save wins.
- Any local program can use the API and read the unencrypted database file.
- `localhost` may try the IPv6 address first, which can add a short delay on the first request.
- There are no automated browser tests.
- Idempotency keys are never cleaned up, and note ids may have gaps.
- Unknown paths under `/api/notes` answer "Note not found."; a database lock timeout on update or delete returns a generic 500 error; control characters other than NUL and unpaired surrogates are accepted in text.
- After a failed update because the note no longer exists, the form stays in edit mode until Cancel is chosen, and choosing Edit replaces an unsaved draft without a warning.
- No test checks that the database is closed when stopping the server throws an exception.
