# Notes Application

## Application overview

A small, single-user notes application that runs on your own machine. You can create, list, view, edit and delete notes, each with a title and a description. Notes are stored in a local H2 database file. It is written in plain Java with a plain HTML, CSS and JavaScript page, uses only the JDK's built-in HTTP server, and needs no external services.

Items marked **(requires confirmation)** are not backed by a completed check in the project files; confirm them before relying on them.

## Features

- Create a note with a title and a description.
- See all notes in a list, newest first, with an empty-list message when there are none.
- Select a note to see its full title, description and timestamps.
- Edit a note (the form is pre-filled with its current values) and delete a note (after a confirmation).
- Validation on create and update: both fields are required, empty or whitespace-only values are rejected, the title is limited to 100 characters and the description to 2000 characters (counted as Unicode characters, so an emoji counts as one). Each invalid field gets its own message, the entered values stay in the form, and invalid input is never saved.
- Duplicate protection: submitting the same create request twice (for example a double-click) creates one note.
- Notes persist across restarts (see "Database storage and persistence").

## Technology stack

- Java, compiled with `maven.compiler.release` 26 (built and tested with JDK 26.0.2)
- JDK built-in HTTP server (`com.sun.net.httpserver`)
- H2 2.5.252 file database, accessed through JDBC
- Gson 2.15.0 for JSON parsing
- HTML, CSS and JavaScript (no frontend framework, no build step)
- Maven (`maven-compiler-plugin` 3.15.0, `maven-surefire-plugin` 3.5.4)
- JUnit Jupiter 5.14.4 for tests

These versions are declared in `pom.xml`.

## Prerequisites

- JDK 26.
- Maven. It was built and tested with Maven 3.9.16; the minimum supported version is not declared in the project **(requires confirmation)**.
- A desktop browser. Manual checks were done in Chrome only (see "Project status and known limitations").

## Setup and run

**In IntelliJ IDEA:** open the project, let IntelliJ import the Maven project, then run the class `org.example.Main` and open `http://localhost:8080/` in your browser. The project contains no saved run configuration, and starting through the IntelliJ interface itself has not been verified **(requires confirmation)**.

**From a command line (verified on Windows with these entries):** compile, then start `org.example.Main` with the compiled classes and the runtime jars from your local Maven repository on the class path:

```
mvn -B compile
java -cp "target/classes;<h2-2.5.252.jar>;<gson-2.15.0.jar>;<error_prone_annotations-2.50.0.jar>" org.example.Main
```

Replace each `<...>` with the path of that jar in your Maven repository. The `;` separator is for Windows; the separator on Linux and macOS (`:`) has not been tried **(requires confirmation)**. The pom does not configure a Maven goal that starts the application.

On start the application logs the database file it uses and the address it listens on, for example `Notes available at http://localhost:8080/`. Stop it with Ctrl+C or the IDE's stop button. Ctrl+C was observed to end the process, and the notes were present after the next start; whether the shutdown hook closes the database cleanly on exit has not been verified **(requires confirmation)**.

### Configuration

Two Java system properties (give them with `-D` before the class name, or in the IDE's VM options):

| Property | Default | Meaning |
|---|---|---|
| `notebook.port` | `8080` | TCP port, 1 to 65535 |
| `notebook.db.path` | `./data/notebook` | H2 database path without the `.mv.db` suffix, resolved against the working directory. Paths containing `;` or `"` are rejected |

## How to use the application

1. Open `http://localhost:8080/`.
2. Enter a title and a description in the "New note" form and choose **Create note**. A success message appears and the note is listed under "Your notes".
3. Select a note's title to see its details. Use **Edit** to change it (the form heading becomes "Edit note" and the button **Save changes**; **Cancel** leaves edit mode) or **Delete** to remove it. Delete asks for confirmation first.
4. If a field is empty, whitespace-only or too long, a message appears next to it and your input stays in the form.

## Database storage and persistence

- Default location: `./data/notebook`, resolved against the working directory the application is started from. H2 stores this as `data/notebook.mv.db`; a `data/notebook.trace.db` file may also appear. When started from the project folder, the files are in the project's `data/` folder.
- Change the location with `-Dnotebook.db.path=<path without .mv.db>`. The application logs the absolute database path at startup.
- Notes persist across restarts. This is covered by an automated restart test and was observed manually (notes were still listed after restarting the application).
- `.gitignore` lists `/data/`, `*.mv.db` and `*.trace.db`, so the database files are not committed.

## How to run the tests

```
mvn -B test
```

The suite has 190 JUnit 5 tests covering normal behaviour, invalid input, missing fields, Not Found cases, duplicate and concurrent create, persistence across a restart, and the web layer. The tests use in-memory or temporary databases and a free port chosen by the system.

## HTTP API (reference)

The page talks to a small JSON API on the same server:

| Method and path | Purpose |
|---|---|
| `GET /api/notes` | List all notes (200) |
| `POST /api/notes` | Create a note. Requires an `Idempotency-Key` header (1 to 64 letters, digits or hyphens) and a JSON body with `title` and `description`. 201 when created, 200 when the same key and content are replayed, 409 when the key is reused with different content |
| `GET /api/notes/{id}` | Get one note (200, or 404 if it does not exist) |
| `PUT /api/notes/{id}` | Replace a note's title and description (200, 400 for invalid input, 404 if it does not exist) |
| `DELETE /api/notes/{id}` | Delete a note (204, or 404 if it does not exist) |

Requests with a body must use `Content-Type: application/json`; bodies are limited to 32 KB. Errors return a JSON object with a code and a message.

## Security notes

- The server listens on `127.0.0.1` only. It checks the Host header on every request, and the Origin header and media type on writes.
- There is no authentication: any local program can call the API. Do not expose the port to a network.
- The H2 database file is not encrypted and is opened without a password, so any local program or user that can read the file can read your notes.
- Responses carry a Content-Security-Policy, `nosniff` and `no-store` headers; the page shows note text as plain text only.

## Project status and known limitations

**Automated tests:** the Maven test suite passed (190 tests, `mvn -B test`: 0 failures, 0 errors, 0 skipped).

**Overall verification status: PARTIALLY_PASSED.** Some manual and cross-browser checks remain incomplete:

- Manual browser checks were done in Chrome only: 15 passed, 1 skipped, 2 partial. Edge and Firefox have not been tested.
- Not verified: starting through the IntelliJ interface and with the default database path **(requires confirmation)**; starting on Linux or macOS **(requires confirmation)**; execution of the JVM shutdown hook on exit; the page's behaviour when a retried create arrives with changed content; and measured response times (all five operations were observed under 2 seconds in Chrome without timing them).

Known limitations (no authentication and the unencrypted database file are described under "Security notes"):

- A late retry of a create after the note was deleted can recreate the note.
- With two browser tabs, the last save wins.
- `localhost` may try the IPv6 address first, which can add a short delay on the first request.
- There are no automated browser tests.
- Idempotency keys are never cleaned up, and note ids may have gaps.
- Unknown paths under `/api/notes` answer "Note not found."; a database lock timeout on update or delete returns a generic 500 error; control characters other than NUL and unpaired surrogates are accepted in text.
- After a failed update because the note no longer exists, the form stays in edit mode until you choose Cancel, and choosing Edit replaces an unsaved draft without a warning.

## Project layout

```
src/main/java/org/example/Main.java            application entry point
src/main/java/org/example/notes/config         settings (port, database path, limits)
src/main/java/org/example/notes/model          Note and related types
src/main/java/org/example/notes/validation     title and description checks
src/main/java/org/example/notes/persistence    H2 access (JDBC, idempotent create)
src/main/java/org/example/notes/service        note operations
src/main/java/org/example/notes/web            HTTP server, routing, JSON, request guards
src/main/resources/static                      index.html, style.css, app.js
src/test/java/org/example/notes                tests
```

See `CHANGELOG.md` for the change history.
