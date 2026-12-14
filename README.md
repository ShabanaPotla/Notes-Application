# Notes Application

## Application overview

A small, single-user notes application that runs on your own machine. You can create, list, view, edit and delete notes, each with a title and a description. Notes are stored in a local H2 database file. It is a Spring Boot 4.2.0 application (Spring MVC, Bean Validation, JDBC) with a plain HTML, CSS and JavaScript page, and it needs no external services.

## Features

- Create a note with a title and a description.
- See all notes in a list, newest first, with an empty-list message when there are none.
- View a single note, edit it (the form is pre-filled) and delete it (after a confirmation).
- Validation on create and update: both fields are required; empty, whitespace-only and non-breaking-space-only values are rejected; the title is limited to 100 characters and the description to 1000. Each invalid field gets its own message, the typed values stay in the form, and invalid input is never saved.
- Notes persist across restarts.
- Every note shows when it was created and last updated (Created and Updated times in the list and in the details panel). Existing notes from before this feature show the time the database was upgraded.
- Search notes by text in the title or description. The server does the search; a live count ("Showing 1-10 of 23 notes") tells you how many notes match.
- Paging: Previous and Next buttons, a "Page X of Y" label and a "Notes per page" selector (5, 10 or 25; default 10).

Length is counted in UTF-16 code units (the unit used by `String.length()` and the HTML `maxlength` attribute), so an emoji counts as 2. Values are stored exactly as entered, without trimming.

## Technology stack

- Java, compiled with `maven.compiler.release` 26 (built and tested with JDK 26.0.2)
- Spring Boot 4.2.0 (Spring Framework 7.1, Tomcat 11, Jackson 3, Hibernate Validator 9). Official JDK 26 support of this Boot line is not confirmed by the Spring project; the project is tested on JDK 26.0.2 (see the tests below)
- H2 2.5.252 file database through Spring `JdbcClient`
- Gson 2.15.0 is still declared in `pom.xml` but is not used (Jackson is the JSON mapper); it is a removal candidate
- HTML, CSS and JavaScript (no frontend framework, no build step)
- JUnit 6 (managed by Spring Boot), Mockito, and Playwright for Java 1.65.1 (test scope) for browser tests

## Prerequisites

- JDK 26 and Maven (tested with Maven 3.10.2).
- A desktop browser for using the page. For the browser tests, Playwright downloads its own Chromium and Firefox the first time the tests run (needs internet access once). The `msedge` and `chrome` channel tests use an installed Edge or Chrome and are skipped, with the reason printed, when they are not installed.

## Run

From the project root:

```
mvn spring-boot:run
```

Then open `http://127.0.0.1:8080/`. (Use `127.0.0.1`: the server listens on the IPv4 loopback address only, and `localhost` may resolve to IPv6.)

Or build and run the jar:

```
mvn clean package -DskipTests
java -jar target/NoteBook-1.0-SNAPSHOT.jar
```

Stop with Ctrl+C.

### Configuration

Use standard Spring Boot properties, for example as program arguments:

| Property | Default | Meaning |
|---|---|---|
| `server.port` | `8080` | TCP port. If it is taken, start-up fails with "Port 8080 was already in use". |
| `spring.datasource.url` | `jdbc:h2:file:./data/notes-v2` | H2 database. The relative path is resolved against the directory you start the application from, so start it from the project root. Use an absolute path (for example `jdbc:h2:file:C:/notes/mynotes`) to store it elsewhere. |
| `notes.allowed-hosts` | `127.0.0.1,localhost` | Host names the server accepts (see "Security notes"). |

Example: `java -jar target/NoteBook-1.0-SNAPSHOT.jar --server.port=9090`.

H2 in embedded mode allows only one process per database file: stop the application before starting a second one on the same file.

## Database storage and persistence

- Default file: `./data/notes-v2` (H2 creates `data/notes-v2.mv.db`). `/data/` is git-ignored.
- The table is created automatically on the first start (`schema.sql`, safe to run on every start).
- This version uses a new database file. The database of the previous build, `./data/notebook`, is not read, not migrated and not touched. Its notes do not appear in this version.
- Notes persist across restarts; this is covered by an automated restart test and by the smoke test.

## How to run the tests

```
mvn clean test
```

runs every test, including the browser tests (the first run downloads the Playwright browsers). Useful variants:

```
mvn test -DexcludedGroups=browser   # fast path, no browsers
mvn test -Dgroups=browser           # browser tests only
mvn -q test -Dtest=NoteServiceTest  # one class
```

The tests cover validation, the repository, the service, the REST controller, error handling, the Host/Origin filter, strict JSON, persistence across restart, response time with 1000 notes, packaging guards and the user interface in headless Chromium, Firefox, Edge and Chrome (Playwright). Tests use in-memory or temporary databases and never touch `./data`.

The packaging check (build the jar, run it, restart it on the same database, check the occupied-port message, then repeat with `mvn spring-boot:run`) is a script:

```
powershell -File scripts/smoke-test.ps1
```

It uses a temporary database and a free port, stops only the processes it starts, and writes a log to `target/smoke-test.log`.

## HTTP API (reference)

| Method and path | Purpose |
|---|---|
| `GET /api/notes` | List notes, newest first (200; `[]` when empty). Optional `q` (text in title or description, case-insensitive, max 100 characters), `limit` (1 to 100) and `offset` (0 or more). Without parameters all notes are returned. The number of matching notes is in the `X-Total-Count` response header; invalid parameters return 400 |
| `POST /api/notes` | Create a note from `{"title": "...", "description": "..."}` (201 with a `Location` header) |
| `GET /api/notes/{id}` | Get one note (200, or 404) |
| `PUT /api/notes/{id}` | Replace title and description (200; 400 invalid; 404 not found) |
| `DELETE /api/notes/{id}` | Delete a note (204, or 404) |

A note is `{"id": 1, "title": "...", "description": "...", "createdAt": "2026-01-01T10:00:00Z", "updatedAt": "2026-01-01T10:00:00Z"}` (timestamps are set by the server, ISO-8601 UTC). Every error has the same JSON shape: `{"status": 400, "error": "Bad Request", "message": "...", "fieldErrors": [{"field": "title", "message": "title must not be blank"}]}`. An invalid body for a missing id returns 400 (validation first). A wrong `Content-Type` is reported as 400, not 415. Title and description must be JSON strings (a number or boolean is rejected).

## Security notes

- The server listens on `127.0.0.1` only and the H2 console is disabled.
- There is no authentication: any program on this machine can call the API. Do not expose the port to a network.
- A request filter accepts only the Host names `127.0.0.1` and `localhost` on the real server port, and rejects a foreign `Origin` on writes, with a 400 error. Side effect: opening the page through another host name, another port mapping or a reverse proxy returns 400 unless you add the name to `notes.allowed-hosts`.
- Responses carry `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'` and `X-Content-Type-Options: nosniff`; API responses are `no-store`. The page writes all note text with `textContent` and has no inline script or style.
- The H2 file is not encrypted and has no password.

## Project layout

```
src/main/java/org/example/notes/NotesApplication.java   Spring Boot entry point
src/main/java/org/example/notes/model                   Note record
src/main/java/org/example/notes/persistence             NoteRepository, JdbcNoteRepository
src/main/java/org/example/notes/service                 NoteService, NoteNotFoundException
src/main/java/org/example/notes/validation              NonBlankText constraint
src/main/java/org/example/notes/web                     controller, request, ApiError, exception handler, request filter
src/main/resources                                      application.properties, schema.sql, static/ (index.html, app.js, style.css, favicon.svg)
src/test/java/org/example/notes                         tests (browser tests in the browser package)
scripts/smoke-test.ps1                                  packaging and run smoke test
```

See `CHANGELOG.md` for the change history.
