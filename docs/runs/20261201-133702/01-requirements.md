---
run_id: "20261201-133702"
stage: requirements-analysis
agent: requirements-analyst
status: submitted
inputs:
  - docs/runs/20261201-133702/01-source-index.md
iteration: 1
created: "2026-12-01"
---

# Requirements: Notes Application

Status: submitted, awaiting Gate 1 human approval. NOT approved.

## 1. Project Overview

A lightweight, single-user, local, web-based CRUD application for notes. A note has a title and a description. The user can create, list, view, update and delete notes. Input is validated and notes are persisted in an H2 database. Source: personal Confluence parent page "Notes Application" (4194305, v4) and user stories US-001 to US-005 (read-only, see `01-source-index.md`). Findings about the existing repository are in `02-analysis.md`; the repository already contains an implementation (commit `2b63583`), and the purpose of this run is an open question (Q-012).

## 2. Scope

- Create a note (title and description).
- View all notes and view one note in full.
- Update a note.
- Delete a note with confirmation.
- Validate mandatory fields.
- Persist notes in H2.

## 3. Out of Scope

From the parent page constraints: authentication and registration, note sharing, file or image attachments, cloud synchronization, multi-user use, non-local deployment. Search, tags, pagination and export are not in the source and are out of scope unless the user adds them.

## 4. User Roles

One role: a single local user with full access to all notes. No login, no other roles (REQ-026).

## 5. Functional Requirements

Priority is the source story priority. A-xxx references are in section 11 and are unconfirmed.

| ID | Requirement | Priority | Acceptance Criteria (test conditions) |
|---|---|---|---|
| REQ-001 | The user shall be able to create a note by entering a title and a description and submitting them. | High | Create option is available; title and description inputs exist; valid input results in a stored note. |
| REQ-002 | After a note is created, the system shall show a success message and the new note shall appear in the notes list. | High | Success message shown after valid create; new note listed without manual database action. |
| REQ-003 | Repeated submission of the same create request shall not create duplicate records. "Duplicate" means the same request submitted repeatedly (A-005, unconfirmed). | High | Submitting the same create request twice (for example double-click or retry) results in exactly one stored note. |
| REQ-004 | The system shall display all saved notes, retrieved from H2, in an organized format, each showing its title. | High | With N saved notes the list shows N entries, each with its title; data comes from the database. |
| REQ-005 | When no notes exist, the system shall show a message saying there are no notes. | High | With an empty store the list area shows the message instead of entries. |
| REQ-006 | The user shall be able to select a note from the list to view its complete details (title and description). | High | Selecting a note shows its full title and description. Screen or panel is a design choice (Q-011). |
| REQ-007 | After a note is created, updated or deleted, the list and any detail display shall show the current stored information. | High | After each modification the displayed data matches stored data. |
| REQ-008 | The user shall be able to edit a note: an Edit option exists, the existing title and description are displayed, and both can be modified. | High | Edit shows pre-filled current values; both fields editable. |
| REQ-009 | On valid update, the system shall save the changes in the database and show a success message. | High | After valid update, stored values equal submitted values and a success message is shown. |
| REQ-010 | If the note to update does not exist, the system shall show an appropriate error and make no change. Wording is open (A-007). | High | Updating a nonexistent note id yields an error message and no stored data change. |
| REQ-011 | The user shall be able to delete a note: a Delete option exists and the system shall request confirmation before deleting. On cancel the note is unchanged. | Medium | Delete asks for confirmation; cancel leaves the note stored and listed. |
| REQ-012 | On confirmed deletion, the system shall remove the record from H2, show a success message, and the note shall no longer appear in the list. | Medium | After confirm: record absent from H2, success message shown, note not listed. |
| REQ-013 | Deleting a nonexistent note shall be handled with an appropriate error and without a crash, consistent with REQ-010 (A-007). | Medium | Deleting a nonexistent id yields an error message, no data change, application keeps running. |
| REQ-014 | Title and description are mandatory. The system shall reject empty and whitespace-only values for both fields on create and on update. | High | Empty and whitespace-only title and description are each rejected on create and on update. |
| REQ-015 | When validation fails, the system shall show a validation message identifying each missing or invalid field. | High | Each failed field has a visible message. |
| REQ-016 | Invalid notes shall not be saved, and an invalid update shall not overwrite the existing valid stored information. | High | After a rejected create the store is unchanged; after a rejected update the stored note equals its prior value. |
| REQ-017 | After a validation failure, the user shall be able to correct the input and resubmit. | High | After rejection the entered values remain editable and a corrected resubmission succeeds. |
| REQ-018 | Notes shall be persisted in an H2 database; create, read, update and delete shall act on H2. File-based persistence is a default assumption (A-004). | High | A created note is retrievable from H2; update and delete are reflected in H2; under A-004 data survives application restart. |

Consolidated duplicates: validation (US-001 AC4, US-003 AC5, US-005 AC1-3) is REQ-014; no-overwrite (US-003 AC10, US-005 AC5-6) is REQ-016; list refresh (US-002 AC7, US-003 AC8, US-004 AC6) is REQ-007.

## 6. Non-Functional Requirements

| ID | Requirement | Measurement / Acceptance Criteria |
|---|---|---|
| REQ-019 | Usability: the user interface shall be simple and user-friendly (source wording). | Source gives no measure. PROPOSED, unconfirmed: create, list, view, edit and delete are all reachable from the UI in a modern browser without documentation. Q-009. |
| REQ-020 | Performance: common operations shall complete within 2 seconds under normal local usage. | Each of create, list, view, update, delete completes in under 2 seconds locally. Dataset size undefined (Q-009). |
| REQ-021 | Reliability: the application shall handle invalid input (including nonexistent ids and malformed requests) without crashing. | Invalid-input tests return an error message and the application serves later requests. |
| REQ-022 | Maintainability: the code shall follow modular practices. | Source gives no measure. Evidence: separated responsibilities (UI, request handling, validation, persistence) shown in architecture and code review. |
| REQ-023 | Data integrity: unintended modification or deletion of notes shall be prevented. | Delete requires confirmation (REQ-011); invalid updates do not overwrite data (REQ-016). Further measures undefined (Q-010). |
| REQ-024 | Compatibility: the application shall support modern desktop web browsers. | Browsers undefined. Assumption A-009: current stable Chrome, Edge, Firefox (unconfirmed). |
| REQ-025 | Testability (project rule, not a Confluence source): automated tests shall be deterministic and cover normal behaviour, invalid input, missing fields and Not Found scenarios. | Test suite runs with Maven; results recorded from actual runs. Framework per A-008. |

## 7. Business Rules

- BR-1: Title and description are mandatory and must contain at least one non-whitespace character (REQ-014).
- BR-2: An invalid create or update never changes stored data (REQ-016).
- BR-3: Deletion requires explicit user confirmation (REQ-011).
- BR-4: The same create request submitted repeatedly yields one record (REQ-003).
- Length limits are NOT a source business rule (A-001).

## 8. Constraints

| ID | Constraint | Source |
|---|---|---|
| REQ-026 | Single-user, local application. No authentication or registration, no sharing, no attachments, no cloud sync. Runs in a local development environment. | Parent, Project Constraints |
| REQ-027 | Technology: frontend HTML/CSS/JavaScript; backend Java; database H2; build Maven; IDE IntelliJ IDEA; version control Git and GitHub. | Parent, Technology Stack |
| REQ-028 | The existing pom.xml (Java release 26) and project structure shall not be changed without human approval. Adding or changing dependencies requires approval. The pom.xml now declares H2, Gson and JUnit Jupiter. | CLAUDE.md; java-testing rules; pom.xml inspected 2026-12-01 |

## 9. Dependencies

- H2 (runtime), Gson and JUnit Jupiter are already declared in pom.xml (no new dependency is proposed by this document).
- Backend web layer: the existing code uses the JDK built-in HTTP server (A-003). A framework would need approval.
- JDK 26 toolchain: availability on the local machine not verified.
- Source stories are version-pinned (US-001 v2, others v1, parent v4). A change to those pages after 2026-12-01 is not reflected here.

## 10. Acceptance Criteria Summary

Acceptance criteria are in the tables above. Source-level coverage: all 42 source acceptance criteria (9 + 7 + 10 + 8 + 8) map to at least one requirement in section 13. Behaviour in the Expected Result of each story is covered by the same requirements. Acceptance has not been tested in this stage.

## 11. Assumptions

All are DEFAULT ASSUMPTIONS, not confirmed by the user and not source requirements. The analyst did not invent them as rules; each matches what the existing code already does or is the minimal reading of the source. Confirm or override at Gate 1.

| ID | Answers | Assumption | Status |
|---|---|---|---|
| A-001 | Q1 | Title max 100 and description max 2000 characters (Unicode code points, on trimmed text). Over-limit input is rejected with a validation message. Existing code uses these values. | Unresolved |
| A-002 | Q3 | Keep Java release 26 as in pom.xml. | Unresolved |
| A-003 | Q2 | Plain JDK HTTP server, static frontend calling a JSON API. API shape is a design matter. | Unresolved |
| A-004 | Q4 | H2 file-based so data survives restart. | Unresolved |
| A-005 | Q5 | Duplicate means the same request submitted repeatedly (double-submit, retry), handled by an idempotency guard. Separate deliberate notes with identical content are allowed. | Unresolved |
| A-006 | Q6, Q7 | List newest first. Each note has a system id and created and updated timestamps (beyond the stories). | Unresolved |
| A-007 | derived | Plain-text messages, wording decided in design. Update and delete of a nonexistent note behave consistently (Not Found error, no data change). | Unresolved |
| A-008 | Q8 | JUnit 5 as test framework. | Unresolved |
| A-009 | derived | Modern desktop browsers means current stable Chrome, Edge and Firefox. | Unresolved |

## 12. Open Questions

- Q-001 to Q-008: ingest questions 1 to 8 (limits, backend, Java release, H2 mode, duplicate, ordering, timestamps, test framework). Each has only the unconfirmed default A-001 to A-008 (mapping in column "Answers"; Q6 and Q7 share A-006).
- Q-009: Is there a measurable definition of "simple UI" and what dataset size applies to the 2-second target (REQ-019, REQ-020)?
- Q-010: Does "data integrity" require anything beyond delete confirmation (REQ-023)?
- Q-011: Is "view individual note" a separate screen or part of the list (REQ-006)? Left to design unless stated.
- Q-012 (ingest question 9): The repository already contains an implementation, tests, README and CHANGELOG in commit `2b63583`, and a previous run (20261124-191246) covers the same stories. Is this run a re-run, an audit or an enhancement, and what is the intended delta? This affects the scope of the architecture and plan.
- Q-013: Do other user stories exist under the Confluence "User Stories section" beyond US-001 to US-005? Not checked, per the ingest scope.
- Q-014: The existing code has request hardening not found in the source (Host and Origin checks, security headers, 32 KiB body cap). Should any of it be a requirement?

No critical ambiguity blocks architecture if the defaults are accepted, but Q-012 should be answered before planning (Gate 2).

## 13. Source Traceability

Key: Parent = 4194305; US-001 = 8355841; US-002 = 8552449; US-003 = 8355867; US-004 = 8355875; US-005 = 8355883. AC n of US-00x written as "US-00x AC n".

| Requirement | Source | Section |
|---|---|---|
| REQ-001 | US-001; Parent | AC 1, 2, 3, 5; Functional Scope 1 |
| REQ-002 | US-001 | AC 6, 7 |
| REQ-003 | US-001 | AC 9 |
| REQ-004 | US-002 | AC 1, 2, 3, 6; Functional Scope 2 |
| REQ-005 | US-002 | AC 5 |
| REQ-006 | US-002; Parent | AC 4; Functional Scope 3 |
| REQ-007 | US-002; US-003; US-004 | US-002 AC 7; US-003 AC 8; US-004 AC 6 |
| REQ-008 | US-003; Parent | AC 1, 2, 3, 4; Functional Scope 4 |
| REQ-009 | US-003 | AC 6, 7 |
| REQ-010 | US-003 | AC 9 |
| REQ-011 | US-004; Parent | AC 1, 2, 4; Functional Scope 5 |
| REQ-012 | US-004 | AC 3, 5, 6, 7 |
| REQ-013 | US-004 | AC 8 |
| REQ-014 | US-001; US-003; US-005; Parent | US-001 AC 4; US-003 AC 5; US-005 AC 1, 2, 3; Functional Scope 6 |
| REQ-015 | US-005 | AC 4 |
| REQ-016 | US-001; US-003; US-005 | US-001 AC 4; US-003 AC 10; US-005 AC 5, 6 |
| REQ-017 | US-005 | AC 7 |
| REQ-018 | Parent; US-001; US-002; US-003; US-004 | Functional Scope 7; US-001 AC 8; US-002 AC 6; US-003 AC 6; US-004 AC 7 |
| REQ-019 | Parent | NFR Usability |
| REQ-020 | Parent | NFR Performance |
| REQ-021 | Parent; US-005 | NFR Reliability; US-005 AC 8 |
| REQ-022 | Parent | NFR Maintainability |
| REQ-023 | Parent | NFR Data Integrity |
| REQ-024 | Parent | NFR Compatibility |
| REQ-025 | CLAUDE.md; java-testing.md | Testing rules (not Confluence) |
| REQ-026 | Parent | Project Constraints |
| REQ-027 | Parent | Technology Stack |
| REQ-028 | CLAUDE.md; java-testing.md; pom.xml | Java and Maven Rules |

### Source AC coverage matrix (US-001 to US-005)

| AC | US-001 | US-002 | US-003 | US-004 | US-005 |
|---|---|---|---|---|---|
| 1 | REQ-001 | REQ-004 | REQ-008 | REQ-011 | REQ-014 |
| 2 | REQ-001 | REQ-004 | REQ-008 | REQ-011 | REQ-014 |
| 3 | REQ-001 | REQ-004 | REQ-008 | REQ-012 | REQ-014 |
| 4 | REQ-014, REQ-016 | REQ-006 | REQ-008 | REQ-011 | REQ-015 |
| 5 | REQ-001 | REQ-005 | REQ-014 | REQ-012 | REQ-016 |
| 6 | REQ-002 | REQ-004, REQ-018 | REQ-009, REQ-018 | REQ-007, REQ-012 | REQ-016 |
| 7 | REQ-002 | REQ-007 | REQ-009 | REQ-012, REQ-018 | REQ-017 |
| 8 | REQ-018 | n/a | REQ-007 | REQ-013 | REQ-021 |
| 9 | REQ-003 | n/a | REQ-010 | n/a | n/a |
| 10 | n/a | n/a | REQ-016 | n/a | n/a |

## 14. Changes from Previous Run (20261124-191246)

- Source page versions identical. All 28 REQ IDs retain the same meaning; none renumbered or reused.
- Added open questions Q-012 (run purpose given existing implementation), Q-013 (other stories), Q-014 (hardening not in source).
- REQ-028 updated: pom.xml now observed with H2, Gson and JUnit Jupiter declared, rather than "no dependencies".
- Added a Parent Functional Scope reference to REQ-004, REQ-008, REQ-011, REQ-014 traceability.
- The previous run's root requirements.md is not overwritten by this stage.

## 15. Approval

- Status: submitted
- Gate 1 user approval: PENDING (not approved)
- Approved by: n/a
- Approval date: n/a
- Required at Gate 1: approve requirements, confirm or override A-001 to A-009, answer Q-009 to Q-014, and decide how the root requirements.md from the previous run is handled.
- Next agent after Gate 1: architect
