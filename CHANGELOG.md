# Changelog

All notable changes to the Notes Application are recorded here.

## [Unreleased] - prepared 2026-11-26 (project version 1.0-SNAPSHOT)

First change set. Nothing has been released, tagged or published.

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
