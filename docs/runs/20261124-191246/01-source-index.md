---
run_id: "20261124-191246"
stage: requirements-ingest
agent: requirements-ingest
status: draft
inputs:
  - Confluence page 4194305 (Notes Application)
  - Confluence page 8355841 (US-001)
  - Confluence page 8552449 (US-002)
  - Confluence page 8355867 (US-003)
  - Confluence page 8355875 (US-004)
  - Confluence page 8355883 (US-005)
iteration: 1
created: "2026-11-24"
---

# Source Index

## Source Information

- Source type: Confluence (Atlassian MCP), read-only access
- Source name: Notes Application (parent page) and child user stories US-001 to US-005
- Workspace: Personal Confluence site `potlashabana.atlassian.net`, personal space `~712020909d75be62e341f6972969b9e9c3de90`, cloudId `6a398bb1-1820-4492-986c-56f1be375406`
- Source URL or identifier: Page IDs listed below (retrieved by the orchestrator; no further pages were read by this agent)
- Retrieval date: 2026-11-24
- Access mode: Read-only. No Confluence content was modified, commented on or published.

| Page title | Page ID | Version | Priority | Status |
|---|---|---|---|---|
| Notes Application (parent) | 4194305 | v4 (modified 2026-11-24) | n/a | n/a |
| US-001 Create a New Note | 8355841 | v2 | High | To Do |
| US-002 View All Notes | 8552449 | v1 | High | To Do |
| US-003 Update an Existing Note | 8355867 | v1 | High | To Do |
| US-004 Delete an Existing Note | 8355875 | v1 | Medium | To Do |
| US-005 Validate Note Input | 8355883 | v1 | High | To Do |

## Retrieved Content

### Relevant Sections

- Parent page: overview, technology, functional scope, non-functional requirements, constraints
- US-001 to US-005: story statement, priority, acceptance criteria (AC)

### Extracted Information

Note: content below was relayed by the orchestrator as a summary of the retrieved pages. Numbering of AC follows the order on each page. Requirement IDs (REQ-xxx) are NOT assigned here; that is the analyst's task.

#### Parent page: Notes Application (4194305)

- Product: lightweight web-based CRUD notes application.
- Technology: Frontend HTML/CSS/JavaScript; Backend Java; Database H2; Build Maven; IDE IntelliJ; VCS Git/GitHub.
- Functional scope: create note (title + description); view all notes; view an individual note; update note; delete note; validate mandatory fields; persist notes in the database.
- Non-functional requirements:
  - Usability: simple UI.
  - Performance: common operations complete in under 2 seconds in the local environment.
  - Reliability: handle invalid input without crashing.
  - Maintainability: modular code.
  - Data integrity: prevent unintended modification or deletion.
  - Compatibility: modern desktop browsers.
- Constraints: single-user, local; no authentication or registration; no sharing; no attachments; no cloud sync; local development environment.

#### US-001 Create a New Note (8355841, High)

1. User has an option to create a note.
2. User can enter a title.
3. User can enter a description.
4. Both title and description are mandatory.
5. Note is saved when input is valid.
6. A success message is shown after creation.
7. The new note appears in the notes list.
8. The note is stored in H2.
9. Repeated submission of the same request must not create duplicate records.

#### US-002 View All Notes (8552449, High)

1. Display all saved notes.
2. Each note shows its title.
3. Notes are presented in an organized format.
4. User can select a note to view its complete details.
5. A message is shown when there are no notes.
6. Notes are retrieved from H2.
7. Display shows updated information after modify/delete.

#### US-003 Update an Existing Note (8355867, High)

1. An Edit option is available.
2. Existing title and description are displayed for editing.
3. User can modify the title.
4. User can modify the description.
5. Mandatory fields are validated before update.
6. Changes are saved in the database.
7. A success message is shown.
8. Updated information appears in the list.
9. An appropriate error is shown if the note does not exist.
10. Invalid updates must not overwrite existing valid information.

#### US-004 Delete an Existing Note (8355875, Medium)

1. A Delete option is available.
2. A confirmation is requested before deleting.
3. The note is deleted on confirmation.
4. The note is unchanged on cancel.
5. A success message is shown.
6. The note no longer appears in the list.
7. The record is removed from H2.
8. Deleting a nonexistent note is handled appropriately.

#### US-005 Validate Note Input (8355883, High)

1. Title must not be empty.
2. Description must not be empty.
3. Whitespace-only values are rejected.
4. Validation messages are shown for missing fields.
5. Invalid notes are not saved.
6. Invalid updates do not overwrite valid information.
7. User can correct and resubmit.
8. Invalid input is handled without crashing.

#### Existing project state (observed by orchestrator, not from Confluence)

- `pom.xml` exists with Java release 26 and no dependencies.
- `src/main/java/org/example/Main.java` exists.
- Per CLAUDE.md, the Java release, dependencies and project structure must not change without human approval.

## Missing Information

- No maximum or minimum length for title or description.
- Java backend framework/web server not specified (for example plain Java HTTP server, Spring Boot, Javalin, Servlets). Choosing one means adding dependencies, which needs approval.
- How the frontend communicates with the backend (REST/JSON API shape, endpoints, status codes) is not defined.
- H2 mode not specified (in-memory vs file-based). "Persist" and "single-user local" imply file-based, but this is not stated.
- Data model fields beyond title and description (id, created/updated timestamps) not specified.
- List ordering (newest first, alphabetical) and pagination/scale expectations not specified.
- Wording and display style of success, error and validation messages not specified.
- Mechanism for duplicate prevention (US-001 AC9) not defined, and "same request" is not defined. Is a note with identical title/description a duplicate, or only a repeated submission of the same request (double-click, retry)?
- Whether view-individual-note is a separate screen/endpoint or part of the list is not defined.
- Testing expectations (framework, coverage) not stated in the source.
- Java 26 in the existing pom.xml: no statement about whether it is intended or must be kept.
- Definition of "modern desktop browsers" (which browsers and versions) not given.
- Definition of "data integrity: prevent unintended modification/deletion" beyond the delete confirmation in US-004 is not given.

## Conflicting Information

- No direct contradictions found between the parent page and the stories.
- Potential tension to confirm: the parent page says "view individual note" is in scope, but no separate story covers it; it appears only in US-002 AC4.
- Potential tension to confirm: the parent page lists Maven/IntelliJ/Git in the technology list, while the existing `pom.xml` targets Java release 26 and has no dependencies (H2 JDBC driver and any web/test library would require adding some). This is not a contradiction in the source, but it needs a human decision.
- US-003 AC9 (note does not exist) and US-004 AC8 (nonexistent note) both require "appropriate" handling without defining the behaviour, so the two may be handled inconsistently.

## Clarification Questions

1. Should title and description have maximum lengths (and what values)? Why it matters: it drives validation rules, DB column sizes and tests.
2. Which Java backend approach is preferred (plain JDK HTTP server vs a framework such as Spring Boot or Javalin)? Why it matters: it determines the dependencies to add, which CLAUDE.md says need human approval.
3. Is Java release 26 in the existing pom.xml intended and to be kept? Why it matters: Java release changes require approval, and the toolchain must be available locally.
4. Should H2 be file-based (data survives restart) or in-memory? Why it matters: it affects persistence acceptance criteria and test isolation.
5. What counts as a duplicate for US-001 AC9: repeated submission of the same request only (idempotency), or any note with identical title and description? Why it matters: it changes the design and the tests.
6. Should the list be ordered (for example newest first)? Why it matters: it affects the UI behaviour and the tests.
7. Should the note include timestamps or other fields not listed in the stories? Why it matters: it shapes the data model.
8. Which testing framework should be used (for example JUnit 5)? Why it matters: adding it requires a dependency approval.

## Handoff

- Status: Source retrieval complete (parent page and 5 user stories, read-only). Requirements are not analyzed or approved.
- Next agent: requirements-analyst
