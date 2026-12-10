---
run_id: "20261124-191246"
stage: requirements-analysis
agent: requirements-analyst
status: submitted
inputs:
  - docs/runs/20261124-191246/01-source-index.md
iteration: 1
created: "2026-11-24"
---

# Requirements: Notes Application

Status: submitted, awaiting Gate 1 human approval. NOT approved.

## 1. Project Overview

A lightweight, single-user, local, web-based CRUD application for notes. A note has a title and a description. The user can create, list, view, update and delete notes. Notes are validated on input and persisted in an H2 database. Source: personal Confluence parent page "Notes Application" (4194305) and user stories US-001 to US-005 (read-only retrieval, see `01-source-index.md`).

## 2. Scope

- Create a note (title and description).
- View all notes and view one note in full.
- Update a note.
- Delete a note with confirmation.
- Validate mandatory fields.
- Persist notes in H2.

## 3. Out of Scope

Taken from the parent page constraints: authentication and registration, sharing, attachments, cloud sync, multi-user use, non-local deployment. Anything not listed in Scope (search, tags, pagination, export) is out of scope unless added by the user.

## 4. Users and Roles

One role: a single local user with full access to all notes. No login and no separate roles (REQ-026).

## 5. Functional Requirements

Priority follows the source story priority (High / Medium). "Default assumption" references (A-xxx) are listed in section 10 and are unconfirmed.

| ID | Requirement | Priority | Acceptance Criteria |
|---|---|---|---|
| REQ-001 | The user shall be able to create a note by entering a title and a description and submitting them. | High | Create option is available; title and description inputs exist; valid input results in a stored note. (AC-001-1, AC-001-2, AC-001-3, AC-001-5) |
| REQ-002 | After a note is created, the system shall show a success message and the new note shall appear in the notes list. | High | Success message displayed after valid create; new note listed without manual database action. (AC-001-6, AC-001-7) |
| REQ-003 | Repeated submission of the same create request shall not create duplicate records. Duplicate = same request submitted repeatedly (see A-005, unconfirmed). | High | Submitting the same create request twice (for example double-click or retry) results in exactly one stored note. (AC-001-9) |
| REQ-004 | The system shall display all saved notes, retrieved from H2, in an organized format, with each note showing its title. | High | With N saved notes, list shows N entries each with its title; data comes from the database. (AC-002-1, AC-002-2, AC-002-3, AC-002-6) |
| REQ-005 | When no notes exist, the system shall show a message saying there are no notes. | High | With empty store, the list area shows the message instead of entries. (AC-002-5) |
| REQ-006 | The user shall be able to select a note from the list to view its complete details (title and description). | High | Selecting a note shows its full title and description. (AC-002-4; parent scope "view individual note") |
| REQ-007 | After a note is created, updated or deleted, the list and any detail display shall show the current stored information. | High | After each modification the displayed data matches the stored data. (AC-002-7, AC-003-8, AC-004-6) |
| REQ-008 | The user shall be able to edit a note: an Edit option is available, the existing title and description are displayed for editing, and both can be modified. | High | Edit shows pre-filled current values; both fields are editable. (AC-003-1, AC-003-2, AC-003-3, AC-003-4) |
| REQ-009 | On valid update, the system shall save the changes in the database and show a success message. | High | After valid update, stored values equal the submitted values and a success message is shown. (AC-003-6, AC-003-7) |
| REQ-010 | If the note to update does not exist, the system shall show an appropriate error and make no change. Message wording is a default assumption (A-007). | High | Updating a nonexistent note id yields an error message and no stored data change. (AC-003-9) |
| REQ-011 | The user shall be able to delete a note: a Delete option is available and the system shall request confirmation before deleting. On cancel the note shall be unchanged. | Medium | Delete asks for confirmation; cancel leaves the note stored and listed. (AC-004-1, AC-004-2, AC-004-4) |
| REQ-012 | On confirmed deletion, the system shall remove the record from H2, show a success message, and the note shall no longer appear in the list. | Medium | After confirm, record is absent from H2, success message shown, note not listed. (AC-004-3, AC-004-5, AC-004-6, AC-004-7) |
| REQ-013 | Deleting a nonexistent note shall be handled with an appropriate error and without a crash. Behaviour shall be consistent with REQ-010 (A-007). | Medium | Deleting a nonexistent note id yields an error message, no data change, application continues. (AC-004-8) |
| REQ-014 | Title and description are mandatory. The system shall reject empty values and whitespace-only values for both fields, on create and on update. | High | Empty title, empty description, whitespace-only title and whitespace-only description are each rejected on create and on update. (AC-001-4, AC-003-5, AC-005-1, AC-005-2, AC-005-3) |
| REQ-015 | When validation fails, the system shall show a validation message identifying each missing or invalid field. | High | Each failed field has a visible message. (AC-005-4) |
| REQ-016 | Invalid notes shall not be saved, and an invalid update shall not overwrite the existing valid stored information. | High | After a rejected create, store is unchanged; after a rejected update, stored note equals its prior value. (AC-001-4, AC-003-10, AC-005-5, AC-005-6) |
| REQ-017 | After a validation failure, the user shall be able to correct the input and resubmit. | High | After a rejection, the entered values remain editable and a corrected resubmission succeeds. (AC-005-7) |
| REQ-018 | Notes shall be persisted in an H2 database; create, read, update and delete operations shall act on H2. Persistence mode is a default assumption (A-004: file-based). | High | Stored note is retrievable from H2 after create; update and delete are reflected in H2; under A-004 data survives application restart. (AC-001-8, AC-002-6, AC-003-6, AC-004-7; parent scope) |

Merged duplicates: validation in US-001 AC4, US-003 AC5 and US-005 AC1-3 is REQ-014; no-overwrite in US-003 AC10 and US-005 AC5-6 is REQ-016; list refresh in US-002 AC7, US-003 AC8 and US-004 AC6 is REQ-007.

## 6. Non-Functional Requirements

| ID | Requirement | Measurement / Acceptance Criteria |
|---|---|---|
| REQ-019 | Usability: the user interface shall be simple. | Source gives no measure. Proposed, unconfirmed: all create, list, view, edit and delete actions are reachable from the application UI in a modern browser without documentation. Needs user confirmation (Q-009). |
| REQ-020 | Performance: common operations (create, list, view, update, delete) shall complete in under 2 seconds in the local environment. | Each operation measured in the local environment completes in under 2 seconds. Dataset size not defined (Q-009). |
| REQ-021 | Reliability: the application shall handle invalid input (including nonexistent ids and malformed requests) without crashing. | Invalid input tests produce an error response or message and the application continues to serve later requests. (AC-005-8) |
| REQ-022 | Maintainability: the code shall be modular. | Source gives no measure. Evidence shall be separation of responsibilities (for example UI, request handling, validation, persistence) shown in the architecture and review. |
| REQ-023 | Data integrity: unintended modification or deletion of notes shall be prevented. | Delete requires confirmation (REQ-011); invalid updates do not overwrite data (REQ-016). Further measures undefined (Q-010). |
| REQ-024 | Compatibility: the application shall work in modern desktop browsers. | Browsers and versions are undefined. Default assumption A-009: current stable Chrome, Edge and Firefox (unconfirmed). |
| REQ-025 | Testability (derived from CLAUDE.md and java-testing rules): automated tests shall be deterministic and cover normal behaviour, invalid input, missing fields and Not Found scenarios. | Test suite executes with Maven; results recorded from actual runs. Framework per A-008. |

## 7. Business Rules

- BR-1: Title and description are both mandatory and must contain at least one non-whitespace character (REQ-014).
- BR-2: An invalid create or update never changes stored data (REQ-016).
- BR-3: Deletion requires explicit user confirmation (REQ-011).
- BR-4: The same create request submitted repeatedly yields one record (REQ-003).
- Length limits are NOT a source business rule; see A-001.

## 8. Constraints

| ID | Constraint | Source |
|---|---|---|
| REQ-026 | Single-user, local application. No authentication or registration, no sharing, no attachments, no cloud sync. Runs in a local development environment. | Parent page, Constraints |
| REQ-027 | Technology: frontend HTML/CSS/JavaScript; backend Java; database H2; build Maven; development in IntelliJ; version control Git/GitHub. | Parent page, Technology |
| REQ-028 | The existing pom.xml (Java release 26, no dependencies) and project structure shall not be changed without human approval. Dependencies (H2 driver, test framework) require approval. | CLAUDE.md Java and Maven Rules; observed pom.xml |

## 9. Dependencies

- H2 database and its JDBC driver: new Maven dependency, approval required (planned at Gate 2).
- Test framework (A-008, JUnit 5): new Maven dependency, approval required.
- Backend web layer: A-003 proposes the JDK built-in HTTP server (module jdk.httpserver) so no web framework dependency is needed. If infeasible, a framework dependency needs approval.
- Local JDK 26 toolchain availability: not verified by this agent.

## 10. Assumptions

All assumptions below are DEFAULT ASSUMPTIONS, proposed by the analyst and NOT confirmed by the user. They need explicit confirmation or change at Gate 1. Not a source requirement.

| ID | Answers | DEFAULT ASSUMPTION | Status |
|---|---|---|---|
| A-001 | Q1 | Title maximum 100 characters; description maximum 2000 characters. Over-limit input is rejected with a validation message. No minimum beyond non-whitespace content. | Unresolved, needs confirmation |
| A-002 | Q3 | Keep Java release 26 as in the existing pom.xml. | Unresolved, needs confirmation |
| A-003 | Q2 | Backend uses the plain JDK HTTP server with no web framework, if feasible. If not feasible, flag to the user, since any framework dependency needs approval. Frontend is static HTML/CSS/JavaScript calling a JSON API. API shape is left to architecture. | Unresolved, needs confirmation |
| A-004 | Q4 | H2 file-based persistence, so data survives restart. | Unresolved, needs confirmation |
| A-005 | Q5 | Duplicate means the same request submitted repeatedly (double-submit, retry). Handled with an idempotency or double-submit guard. Notes with identical title and description entered as separate deliberate requests are allowed. | Unresolved, needs confirmation |
| A-006 | Q6, Q7 | Notes listed newest first. Each note has a system id and created and updated timestamps. The timestamps are an addition beyond the stories and are shown only if the user accepts them. | Unresolved, needs confirmation |
| A-007 | derived | Success, error and validation messages use plain text, wording decided in design. Nonexistent-note update and delete are handled consistently (Not Found error, no data change). | Unresolved, needs confirmation |
| A-008 | Q8 | JUnit 5 as test framework. | Unresolved, needs confirmation |
| A-009 | derived | "Modern desktop browsers" means current stable Chrome, Edge and Firefox. | Unresolved, needs confirmation |

## 11. Open Questions

- Q-001 to Q-008 correspond to the 8 clarification questions in the source index and are answered only by the unconfirmed defaults A-001 to A-006 and A-008 (Q1 to A-001, Q2 to A-003, Q3 to A-002, Q4 to A-004, Q5 to A-005, Q6 and Q7 to A-006, Q8 to A-008). Confirm or override each at Gate 1.
- Q-009: Is there a measurable definition of "simple UI", and what dataset size applies to the 2-second target (REQ-019, REQ-020)?
- Q-010: Does "data integrity" require anything beyond delete confirmation (REQ-023)?
- Q-011: Is "view individual note" a separate screen or part of the list (REQ-006)? Left to design unless the user states otherwise.

No critical ambiguity blocks architecture if the user accepts the defaults; none of the defaults is valid until confirmed.

## 12. Source Traceability

Source key: Parent = page 4194305; US-001 = 8355841; US-002 = 8552449; US-003 = 8355867; US-004 = 8355875; US-005 = 8355883. AC-nnn-k means US-nnn acceptance criterion k.

| Requirement ID | Source | Source Section |
|---|---|---|
| REQ-001 | US-001; Parent | AC 1, 2, 3, 5; Functional scope |
| REQ-002 | US-001 | AC 6, 7 |
| REQ-003 | US-001 | AC 9 |
| REQ-004 | US-002 | AC 1, 2, 3, 6 |
| REQ-005 | US-002 | AC 5 |
| REQ-006 | US-002; Parent | AC 4; Functional scope (view individual note) |
| REQ-007 | US-002; US-003; US-004 | US-002 AC 7; US-003 AC 8; US-004 AC 6 |
| REQ-008 | US-003 | AC 1, 2, 3, 4 |
| REQ-009 | US-003 | AC 6, 7 |
| REQ-010 | US-003 | AC 9 |
| REQ-011 | US-004 | AC 1, 2, 4 |
| REQ-012 | US-004 | AC 3, 5, 6, 7 |
| REQ-013 | US-004 | AC 8 |
| REQ-014 | US-001; US-003; US-005 | US-001 AC 4; US-003 AC 5; US-005 AC 1, 2, 3 |
| REQ-015 | US-005 | AC 4 |
| REQ-016 | US-001; US-003; US-005 | US-001 AC 4; US-003 AC 10; US-005 AC 5, 6 |
| REQ-017 | US-005 | AC 7 |
| REQ-018 | Parent; US-001; US-002; US-003; US-004 | Functional scope (persist); US-001 AC 8; US-002 AC 6; US-003 AC 6; US-004 AC 7 |
| REQ-019 | Parent | Non-functional: Usability |
| REQ-020 | Parent | Non-functional: Performance |
| REQ-021 | Parent; US-005 | Non-functional: Reliability; US-005 AC 8 |
| REQ-022 | Parent | Non-functional: Maintainability |
| REQ-023 | Parent | Non-functional: Data integrity |
| REQ-024 | Parent | Non-functional: Compatibility |
| REQ-025 | CLAUDE.md; .claude/rules/java-testing.md | Java and Maven Rules; Testing (project rule, not a Confluence source) |
| REQ-026 | Parent | Constraints |
| REQ-027 | Parent | Technology |
| REQ-028 | CLAUDE.md; pom.xml | Java and Maven Rules; observed project state |

### Acceptance Criteria Traceability Matrix

Every source acceptance criterion maps to at least one requirement.

| US-001 AC | REQ | US-002 AC | REQ | US-003 AC | REQ | US-004 AC | REQ | US-005 AC | REQ |
|---|---|---|---|---|---|---|---|---|---|
| 1 | REQ-001 | 1 | REQ-004 | 1 | REQ-008 | 1 | REQ-011 | 1 | REQ-014 |
| 2 | REQ-001 | 2 | REQ-004 | 2 | REQ-008 | 2 | REQ-011 | 2 | REQ-014 |
| 3 | REQ-001 | 3 | REQ-004 | 3 | REQ-008 | 3 | REQ-012 | 3 | REQ-014 |
| 4 | REQ-014, REQ-016 | 4 | REQ-006 | 4 | REQ-008 | 4 | REQ-011 | 4 | REQ-015 |
| 5 | REQ-001 | 5 | REQ-005 | 5 | REQ-014 | 5 | REQ-012 | 5 | REQ-016 |
| 6 | REQ-002 | 6 | REQ-004, REQ-018 | 6 | REQ-009, REQ-018 | 6 | REQ-007, REQ-012 | 6 | REQ-016 |
| 7 | REQ-002 | 7 | REQ-007 | 7 | REQ-009 | 7 | REQ-012, REQ-018 | 7 | REQ-017 |
| 8 | REQ-018 | | | 8 | REQ-007 | 8 | REQ-013 | 8 | REQ-021 |
| 9 | REQ-003 | | | 9 | REQ-010 | | | | |
| | | | | 10 | REQ-016 | | | | |

Total: 9 + 7 + 10 + 8 + 8 = 42 source AC, all covered.

## 13. Approval

- Status: submitted
- Gate 1 user approval: PENDING (not approved)
- Approved by: n/a
- Approval date: n/a
- Required at Gate 1: approve requirements and confirm or override assumptions A-001 to A-009 and answer Q-009 to Q-011.
- Next agent after Gate 1: architect
