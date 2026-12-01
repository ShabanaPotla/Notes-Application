---
run_id: "20261201-133702"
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
created: "2026-12-01"
---

# Source Index

## Source Information

- Source type: Confluence (Atlassian MCP), read-only access (getAccessibleAtlassianResources, getConfluenceContent only)
- Source name: Notes Application (parent page) and child user stories US-001 to US-005
- Workspace: Personal Confluence site `https://potlashabana.atlassian.net`, cloudId `6a398bb1-1820-4492-986c-56f1be375406`, spaceId `131074`. This was the only site accessible to the connection, and it matches the previous run's workspace.
- Source URL or identifier: Page IDs listed below. Only these six pages were read. No search, crawl or other pages.
- Retrieval date: 2026-12-01
- Access mode: Read-only. No Confluence content was modified, commented on or published.
- Reference only: `docs/runs/20261124-191246/01-source-index.md` was read and not modified.

| Page title | Page ID | Version | Version date | Priority | Status |
|---|---|---|---|---|---|
| Notes Application (parent) | 4194305 | v4 | 2026-11-24 | n/a | n/a |
| US-001 – Create a New Note | 8355841 | v2 | 2026-11-24 | High | To Do |
| US-002 – View All Notes | 8552449 | v1 | 2026-11-24 | High | To Do |
| US-003 – Update an Existing Note | 8355867 | v1 | 2026-11-24 | High | To Do |
| US-004 – Delete an Existing Note | 8355875 | v1 | 2026-11-24 | Medium | To Do |
| US-005 – Validate Note Input | 8355883 | v1 | 2026-11-24 | High | To Do |

Comparison to previous run (20261124-191246): page versions are identical, so the source content is unchanged. Unlike the previous index, the content below is verbatim from the retrieved pages, not a relayed summary.

## Retrieved Content

### Relevant Sections

- Parent page: Project Description, Project Objectives, Technology Stack, Functional Scope, Non-Functional Requirements, Project Constraints, Expected Outcome, Requirements Management
- US-001 to US-005: Story ID, Title, Priority, Status, User Story, Acceptance Criteria, Expected Result

### Extracted Information (verbatim)

REQ IDs are not assigned here. That is the requirements-analyst's task.

#### Parent page: Notes Application (4194305, v4)

**Project Description**

The Notes Application is a lightweight web-based application designed to help users create, view, update, and delete their personal notes.

The application provides a simple and user-friendly interface where users can maintain important information digitally.

The primary objective is to develop a functional CRUD-based application with persistent data storage using the H2 database.

**Project Objectives**

- Provide functionality to create and manage personal notes.
- Allow users to view all saved notes.
- Support updating existing notes.
- Allow users to delete unwanted notes.
- Validate user inputs before saving information.
- Maintain data persistence using the H2 database.

**Technology Stack**

| Component | Technology |
| --- | --- |
| Frontend | HTML, CSS, JavaScript |
| Backend | Java |
| Database | H2 Database |
| Build Tool | Apache Maven |
| IDE | IntelliJ IDEA |
| Version Control | Git and GitHub |

**Functional Scope**

1. Create a new note with a title and description.
2. View all available notes.
3. View individual note details.
4. Update existing notes.
5. Delete existing notes.
6. Validate mandatory input fields.
7. Persist note information in the database.

**Non-Functional Requirements**

- Usability: Simple and user-friendly interface.
- Performance: Common operations should complete within 2 seconds under normal local usage.
- Reliability: Handle invalid inputs without application crashes.
- Maintainability: Follow modular coding practices.
- Data Integrity: Prevent unintended modification or deletion of notes.
- Compatibility: Support modern desktop web browsers.

**Project Constraints**

- Single-user local application.
- No authentication or registration.
- No note-sharing functionality.
- No file or image attachments.
- No cloud synchronization.
- Application initially runs in a local development environment.

**Expected Outcome**

A fully functional Notes Application supporting Create, Read, Update, and Delete operations, with input validation and persistent storage through H2.

**Requirements Management**

Individual functional requirements are maintained as separate user-story pages under the User Stories section of this workspace.

Each user-story page contains its story ID, description, priority, and acceptance criteria.

The Agentic SDLC Pipeline will use this project description as the common project context and retrieve individual user stories to execute the SDLC workflow.

#### US-001 – Create a New Note (8355841, v2)

**Story ID:** US-001 | **Title:** Create a New Note | **Priority:** High | **Status:** To Do

**User Story:** As a user, I want to create a new note with a title and description so that I can save important information.

**Acceptance Criteria**

1. The application must provide an option to create a new note.
2. The user must be able to enter a note title.
3. The user must be able to enter a note description.
4. Both title and description are mandatory.
5. The application must save the note when valid information is provided.
6. A success message must be displayed after successful creation.
7. The newly created note must appear in the notes list.
8. The note must be stored in the H2 database.
9. The application must not create duplicate records due to repeated submission of the same request.

**Expected Result:** The user can successfully create and save a note, and the newly created note is visible in the application.

#### US-002 – View All Notes (8552449, v1)

**Story ID:** US-002 | **Title:** View All Notes | **Priority:** High | **Status:** To Do

**User Story:** As a user, I want to view all my saved notes so that I can easily access my information.

**Acceptance Criteria**

1. The application must display all saved notes.
2. Each note must display its title.
3. Notes must be displayed in an organized format.
4. The user must be able to select a note to view its complete details.
5. An appropriate message must be displayed when no notes are available.
6. Notes must be retrieved from the H2 database.
7. The application must display updated information after a note is modified or deleted.

**Expected Result:** The user can view all saved notes and access the complete details of an individual note.

#### US-003 – Update an Existing Note (8355867, v1)

**Story ID:** US-003 | **Title:** Update an Existing Note | **Priority:** High | **Status:** To Do

**User Story:** As a user, I want to edit an existing note so that I can update information whenever required.

**Acceptance Criteria**

1. The application must provide an Edit option for existing notes.
2. The selected note's existing title and description must be displayed.
3. The user must be able to modify the title.
4. The user must be able to modify the description.
5. The application must validate mandatory fields before updating.
6. The updated information must be saved in the database.
7. A success message must be displayed after updating.
8. The updated information must appear in the notes list.
9. The application must display an appropriate error if the requested note does not exist.
10. Invalid updates must not overwrite existing valid information.

**Expected Result:** The user can edit an existing note and successfully save the updated information.

#### US-004 – Delete an Existing Note (8355875, v1)

**Story ID:** US-004 | **Title:** Delete an Existing Note | **Priority:** Medium | **Status:** To Do

**User Story:** As a user, I want to delete an existing note so that I can remove information that is no longer required.

**Acceptance Criteria**

1. The application must provide a Delete option for existing notes.
2. The application must request confirmation before deleting a note.
3. The note must be deleted when the user confirms the action.
4. The note must remain unchanged when the user cancels deletion.
5. A success message must be displayed after successful deletion.
6. The deleted note must no longer appear in the notes list.
7. The corresponding record must be removed from the H2 database.
8. The application must handle attempts to delete a nonexistent note appropriately.

**Expected Result:** The user can safely delete unwanted notes after confirming the deletion action.

#### US-005 – Validate Note Input (8355883, v1)

**Story ID:** US-005 | **Title:** Validate Note Input | **Priority:** High | **Status:** To Do

**User Story:** As a user, I want the application to validate note information so that I cannot accidentally save incomplete notes.

**Acceptance Criteria**

1. The title field must not be empty.
2. The description field must not be empty.
3. The application must reject inputs containing only whitespace.
4. Appropriate validation messages must be displayed for missing mandatory fields.
5. Invalid notes must not be saved.
6. Invalid updates must not overwrite existing valid information.
7. The user must be able to correct invalid information and submit it again.
8. The application must handle invalid input without crashing.

**Expected Result:** The application accepts valid note information and prevents incomplete or invalid notes from being saved.

#### Existing project state (from the previous index, not re-verified in this stage, not from Confluence)

- Previous run recorded `pom.xml` with Java release 26 and no dependencies, and `src/main/java/org/example/Main.java`. Per CLAUDE.md, the Java release, dependencies and project structure must not change without human approval. The analyst or architect should re-inspect `pom.xml`.

## Missing Information

- No maximum or minimum length for title or description.
- Java backend framework or web server not specified (plain JDK HTTP server, Spring Boot, Javalin, Servlets). Choosing one adds dependencies, which needs approval.
- Frontend-backend communication (REST/JSON API shape, endpoints, status codes) not defined.
- H2 mode not specified (in-memory or file-based). "Persistent" and "single-user local" imply file-based, but this is not stated.
- Data model beyond title and description (id, created/updated timestamps) not specified.
- List ordering and pagination/scale expectations not specified.
- Wording and display style of success, error and validation messages not specified.
- Duplicate prevention mechanism (US-001 AC9) not defined, and "same request" is not defined.
- Whether view-individual-note is a separate screen/endpoint or part of the list is not defined.
- Testing expectations (framework, coverage) not stated.
- No statement about whether Java release 26 in the existing pom.xml is intended.
- "Modern desktop web browsers" is not defined (which browsers and versions).
- "Prevent unintended modification or deletion" is not defined beyond the US-004 confirmation.
- The parent page refers to a "User Stories section" but only the five listed stories were read, per instruction. Whether other stories exist was not checked.

## Conflicting Information

- No direct contradictions between the parent page and the stories.
- Potential tension: the parent Functional Scope item 3 ("View individual note details") has no dedicated story. It appears only in US-002 AC4.
- Potential tension: the parent lists Maven as the build tool and H2 as the database, while the existing pom.xml (per the previous run) has no dependencies, so H2 and any web or test library would need approval.
- US-003 AC9 and US-004 AC8 both require "appropriate" handling of a nonexistent note without defining the behaviour, so they could end up inconsistent.
- US-003 AC5/AC10, US-001 AC4 and US-005 overlap on validation, so the analyst should consolidate them.
- Story Status is "To Do" on all stories, which is consistent with a not-yet-implemented application. The repository already has an "Initial release: Notes Application" commit, so the actual implementation state is unclear (not verified here).

## Clarification Questions

1. Should title and description have maximum lengths (and what values)? Why it matters: it drives validation rules, DB column sizes and tests.
2. Which Java backend approach is preferred (plain JDK HTTP server or a framework such as Spring Boot or Javalin)? Why it matters: it determines the dependencies to add, which need human approval.
3. Is Java release 26 in the existing pom.xml intended and to be kept? Why it matters: Java release changes need approval, and the toolchain must be available locally.
4. Should H2 be file-based or in-memory? Why it matters: it affects persistence acceptance criteria and test isolation.
5. What counts as a duplicate for US-001 AC9: a repeated submission of the same request only, or any note with identical title and description? Why it matters: it changes the design and tests.
6. Should the list be ordered (for example newest first)? Why it matters: it affects UI behaviour and tests.
7. Should notes include timestamps or other fields not listed? Why it matters: it shapes the data model.
8. Which testing framework should be used (for example JUnit 5)? Why it matters: adding it requires dependency approval.
9. Does the repository's existing "Initial release: Notes Application" commit mean parts of this are already implemented, and is this run a greenfield build, an enhancement or a re-run? Why it matters: it changes the scope of the architecture and plan.

User answers: none received yet. Answers must be recorded here or passed on to the analyst.

## Handoff

- Run ID: 20261201-133702
- Stage: requirements-ingest
- Status: Source retrieval complete (parent page and 5 user stories, read-only). Requirements are not analyzed or approved.
- Next agent: requirements-analyst
