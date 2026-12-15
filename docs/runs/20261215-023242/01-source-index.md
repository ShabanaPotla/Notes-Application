# 01 Source Index

- Run ID: 20261215-023242
- Stage: Requirements Ingest
- Retrieval date: 2026-12-15
- Source type: Confluence (Atlassian MCP, read-only)
- Site: potlashabana.atlassian.net (cloudId 6a398bb1-1820-4492-986c-56f1be375406)
- Space ID (all pages): 131074 (all six pages report the same spaceId)
- Pages fetched: exactly 6 (5 stories + 1 parent context). No search, crawl or writes performed.
- Approval status: NOT approved. Raw ingest only; Gate 1 not reached.

## Page Inventory

| Page ID | Title | Role | Version | Last modified (UTC) | Created (UTC) | Priority | Story Status |
|---|---|---|---|---|---|---|---|
| 4194305 | Notes Application | Parent, context only | 4 | 2026-11-24T04:50:07Z | 2026-11-03T06:31:58Z | n/a | n/a |
| 8355841 | US-001 - Create a New Note | Story | 2 | 2026-11-24T04:58:01Z | 2026-11-24T04:49:54Z | High | To Do |
| 8552449 | US-002 - View All Notes | Story | 1 | 2026-11-24T04:59:02Z | 2026-11-24T04:58:09Z | High | To Do |
| 8355867 | US-003 - Update an Existing Note | Story | 1 | 2026-11-24T04:59:33Z | 2026-11-24T04:58:12Z | High | To Do |
| 8355875 | US-004 - Delete an Existing Note | Story | 1 | 2026-11-24T04:59:59Z | 2026-11-24T04:58:14Z | Medium | To Do |
| 8355883 | US-005 - Validate Note Input | Story | 1 | 2026-11-24T05:00:35Z | 2026-11-24T04:58:19Z | High | To Do |

Note: "Last modified" is the current version's createdAt timestamp from page metadata. Author of all versions: Potla Shabana.

## Parent Context (page 4194305, "Notes Application") - context only

Description: Lightweight web-based application to create, view, update and delete personal notes; functional CRUD app with persistent storage in H2.

Objectives: create/manage notes; view all notes; update; delete; validate inputs before saving; persist in H2.

Technology stack (verbatim table):
- Frontend: HTML, CSS, JavaScript
- Backend: Java
- Database: H2 Database
- Build Tool: Apache Maven
- IDE: IntelliJ IDEA
- Version Control: Git and GitHub

Functional scope:
1. Create a new note with a title and description.
2. View all available notes.
3. View individual note details.
4. Update existing notes.
5. Delete existing notes.
6. Validate mandatory input fields.
7. Persist note information in the database.

Non-functional requirements (verbatim):
- Usability: Simple and user-friendly interface.
- Performance: Common operations should complete within 2 seconds under normal local usage.
- Reliability: Handle invalid inputs without application crashes.
- Maintainability: Follow modular coding practices.
- Data Integrity: Prevent unintended modification or deletion of notes.
- Compatibility: Support modern desktop web browsers.

Constraints:
- Single-user local application.
- No authentication or registration.
- No note-sharing functionality.
- No file or image attachments.
- No cloud synchronization.
- Application initially runs in a local development environment.

Expected outcome: Fully functional Notes Application supporting CRUD, input validation and persistent storage through H2.

Requirements management (verbatim intent): individual functional requirements are separate user-story pages; the Agentic SDLC Pipeline uses this page as common project context and retrieves individual stories.

## US-001 - Create a New Note (page 8355841)

Priority: High. Status: To Do.
User story: As a user, I want to create a new note with a title and description so that I can save important information.

Acceptance criteria (verbatim):
1. The application must provide an option to create a new note.
2. The user must be able to enter a note title.
3. The user must be able to enter a note description.
4. Both title and description are mandatory.
5. The application must save the note when valid information is provided.
6. A success message must be displayed after successful creation.
7. The newly created note must appear in the notes list.
8. The note must be stored in the H2 database.
9. The application must not create duplicate records due to repeated submission of the same request.

Expected result: The user can successfully create and save a note, and the newly created note is visible in the application.

## US-002 - View All Notes (page 8552449)

Priority: High. Status: To Do.
User story: As a user, I want to view all my saved notes so that I can easily access my information.

Acceptance criteria (verbatim):
1. The application must display all saved notes.
2. Each note must display its title.
3. Notes must be displayed in an organized format.
4. The user must be able to select a note to view its complete details.
5. An appropriate message must be displayed when no notes are available.
6. Notes must be retrieved from the H2 database.
7. The application must display updated information after a note is modified or deleted.

Expected result: The user can view all saved notes and access the complete details of an individual note.

## US-003 - Update an Existing Note (page 8355867)

Priority: High. Status: To Do.
User story: As a user, I want to edit an existing note so that I can update information whenever required.

Acceptance criteria (verbatim):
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

Expected result: The user can edit an existing note and successfully save the updated information.

## US-004 - Delete an Existing Note (page 8355875)

Priority: Medium. Status: To Do.
User story: As a user, I want to delete an existing note so that I can remove information that is no longer required.

Acceptance criteria (verbatim):
1. The application must provide a Delete option for existing notes.
2. The application must request confirmation before deleting a note.
3. The note must be deleted when the user confirms the action.
4. The note must remain unchanged when the user cancels deletion.
5. A success message must be displayed after successful deletion.
6. The deleted note must no longer appear in the notes list.
7. The corresponding record must be removed from the H2 database.
8. The application must handle attempts to delete a nonexistent note appropriately.

Expected result: The user can safely delete unwanted notes after confirming the deletion action.

## US-005 - Validate Note Input (page 8355883)

Priority: High. Status: To Do.
User story: As a user, I want the application to validate note information so that I cannot accidentally save incomplete notes.

Acceptance criteria (verbatim):
1. The title field must not be empty.
2. The description field must not be empty.
3. The application must reject inputs containing only whitespace.
4. Appropriate validation messages must be displayed for missing mandatory fields.
5. Invalid notes must not be saved.
6. Invalid updates must not overwrite existing valid information.
7. The user must be able to correct invalid information and submit it again.
8. The application must handle invalid input without crashing.

Expected result: The application accepts valid note information and prevents incomplete or invalid notes from being saved.

## Priority Summary

- High: US-001, US-002, US-003, US-005
- Medium: US-004

## Missing Information

- No maximum length for title or description.
- No definition of "organized format" (US-002 AC3): sort order, grouping, pagination not stated.
- No defined wording for success, error, validation or empty-state messages.
- No definition of "appropriate" handling/error for nonexistent notes (US-003 AC9, US-004 AC8): HTTP status, UI message not stated.
- No note fields beyond title and description (e.g., timestamps, ID format) are specified.
- No API/endpoint contract, URL structure or UI layout/mockups.
- H2 mode not specified (in-memory vs file-based); "persistent storage" implies file-based.
- No explicit test or coverage expectations on the pages.
- Story pages carry no stable REQ IDs; story IDs only (REQ IDs to be assigned by requirements-analyst).
- Sorting/search/paging not mentioned in these pages. Repository history (commit 2232b30) references timestamps and server-side search with paging (REQ-002, REQ-003 of an earlier run); these are NOT in the fetched pages.
- Whether this run is a baseline build or a change to the existing application is unanswered (state.json notes this question is open).

## Ambiguities and Conflicts

- Duplicate prevention (US-001 AC9): "repeated submission of the same request" is undefined; could mean double-click/idempotent submit, or content-based uniqueness. Business-level duplicates (same title/description) are not addressed; multiple notes with identical content may be legitimate.
- Overlap: US-005 AC5 and AC6 repeat US-001 AC4/US-003 AC5/AC10 (validation, no overwrite on invalid update). Not contradictory, but traceability should de-duplicate.
- US-002 AC2 "Each note must display its title" vs AC4 "select a note to view complete details": list shows title only; whether a description preview is allowed is unclear.
- US-002 AC7 depends on US-003 and US-004 (cross-story dependency).
- Parent page functional scope lists "View individual note details" as a separate item; it is covered only inside US-002 AC4 (no dedicated story).
- Parent page lists the Confluence-hosted frontend as HTML/CSS/JavaScript with a Java backend; framework not specified (e.g., servlet, Spring Boot). Existing pom.xml must be inspected by later stages; no change of Java version or dependencies without approval.
- Parent Compatibility NFR "modern desktop web browsers" is not specific.
- All story statuses are "To Do" although repository history shows earlier runs implemented notes functionality; the Confluence status may be stale relative to the codebase.
- Parent "Data Integrity: Prevent unintended modification or deletion" is consistent with US-004 confirmation but has no corresponding story AC for modification.
- No contradictions found between story pages themselves.

## Clarification Questions (for user)

1. Is this run a baseline build or an enhancement to the existing application? Matters because prior runs and the repo already contain implemented features, and scope/traceability differ.
2. Should the earlier-added timestamps and search with paging remain in scope? They are absent from these pages; if kept they need source requirements.
3. Define "duplicate" for US-001 AC9: only repeated identical submissions (double-click/retry), or also identical content?
4. Maximum title and description lengths?
5. Required ordering and format of the notes list (US-002 AC3)?
6. H2 storage mode: file-based persistent or in-memory?
7. Any wording requirements for messages, or is analyst discretion acceptable?

## Compliance Notes

- Read-only access used; no pages edited, commented on or created.
- No credentials or tokens were encountered or recorded.
- state.json was not modified.
