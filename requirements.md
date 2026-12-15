---
run_id: "20261210-140013"
stage: requirements-analysis
agent: requirements-analyst
status: approved
approved_date: "2026-12-10"
approved_by: "user (direct)"
inputs:
  - docs/runs/20261210-140013/01-source-index.md
iteration: 2
created: "2026-12-10"
---

Replaces the prior version of this file from run 20261201-133702 (preserved in git history). Run artifact: `docs/runs/20261210-140013/01-requirements.md`.

# Requirements: Notes Application

Status: approved on 2026-12-10 by user (direct), Gate 1. Approval is recorded in `state.json` under `approvals.gate1_note`.

Source for every item: Confluence page "Notes Application" (ID 4194305, v4), referred to below as SRC, plus the user answers given at Gate 1 (referred to as ANS-Q-nnn / ANS-A-nnn). Nothing in this document comes from elsewhere. REQ IDs are unchanged from iteration 1. See `02-analysis.md` for the reasoning.

## 1. Project Overview

A lightweight, web-based, single-user application for creating, viewing, updating and deleting personal notes, with a simple interface, input validation and persistent storage in H2 (SRC: Project Description, Project Objectives, Expected Outcome). This run is a new build. The whole "Notes Application" page is in scope (ANS-Q-001). The application is a Spring Boot application (ANS-Q-010, CON-008).

## 2. Scope

In scope: the seven functional scope items on the source page (REQ-001 to REQ-007) and the six non-functional items (REQ-008 to REQ-013), within the constraints in section 8. The whole "Notes Application" page is the scope for this run; no specific user story or ENH-xxx is selected (ANS-Q-001, ANS-Q-009).

## 3. Out of Scope

Stated on the source page (SRC: Project Constraints):
- User authentication or registration
- Note sharing
- File or image attachments
- Cloud synchronization
- Multi-user use

Also out of scope (ANS-Q-008): additional note attributes such as created or updated timestamps.

Any enhancement (ENH-xxx) and any feature not listed in section 5 is not in this document.

## 4. User Roles

- User: a single local user who manages their own notes (SRC: Project Constraints, "single-user local application"). No other roles exist and there is no authentication.

## 5. Functional Requirements

| ID | Requirement | Source |
|----|-------------|--------|
| REQ-001 | The system shall allow the user to create a new note consisting of a title and a description. Both fields are mandatory (BR-001). | SRC: Functional Scope 1; ANS-Q-002 |
| REQ-002 | The system shall allow the user to view all available (saved) notes. When there are no notes, the system shall display an empty-state message (BR-005). | SRC: Functional Scope 2; Objectives; ANS-Q-007 |
| REQ-003 | The system shall allow the user to view the details of an individual note (title and description). | SRC: Functional Scope 3 |
| REQ-004 | The system shall allow the user to update an existing note. The same validation as REQ-006 applies. | SRC: Functional Scope 4; Objectives |
| REQ-005 | The system shall allow the user to delete an existing note. The user shall be asked to confirm before the deletion is carried out (BR-006). | SRC: Functional Scope 5; Objectives; ANS-Q-004 |
| REQ-006 | The system shall validate title and description before a note is created or updated, per BR-001 to BR-003. Invalid input shall be rejected with HTTP 400 and a clear message identifying the invalid field, and the note shall not be stored or changed. | SRC: Functional Scope 6; Objectives; ANS-Q-002, ANS-Q-003 |
| REQ-007 | The system shall persist note information in an H2 database so that saved notes are retained. | SRC: Functional Scope 7; Objectives; Technology Stack |

## 6. Non-Functional Requirements

| ID | Category | Requirement | Source |
|----|----------|-------------|--------|
| REQ-008 | Usability | The interface shall be simple and user-friendly. No measurable criterion is given; it is reviewed qualitatively (see section 10). | SRC: NFR |
| REQ-009 | Performance | Common operations (create, list, view, update, delete; A-004) shall complete within 2 seconds under normal local usage. | SRC: NFR |
| REQ-010 | Reliability | The system shall handle invalid inputs without crashing. Invalid input returns HTTP 400 (REQ-006); a reference to a note that does not exist returns HTTP 404 (BR-007). | SRC: NFR; ANS-Q-003, ANS-Q-007 |
| REQ-011 | Maintainability | The code shall follow modular coding practices. No measurable criterion is given; it is reviewed qualitatively at code review. | SRC: NFR |
| REQ-012 | Data integrity | The system shall prevent unintended modification or deletion of notes. The mechanism is the delete confirmation (REQ-005, BR-006), and a note changes only through an explicit update or delete action. "Unintended" means accidental or invalid operations, not malicious actors (A-005). | SRC: NFR; ANS-Q-004, ANS-A-005 |
| REQ-013 | Compatibility | The application shall work in the latest stable versions of Google Chrome, Microsoft Edge and Mozilla Firefox on desktop. | SRC: NFR; ANS-Q-005 |

## 7. Business Rules

All rules below come from user answers at Gate 1.

| ID | Rule | Source |
|----|------|--------|
| BR-001 | Title and description are both mandatory. | ANS-Q-002 |
| BR-002 | Neither title nor description may be blank or whitespace-only. | ANS-Q-003 |
| BR-003 | Title length is at most 100 characters. Description length is at most 1000 characters. | ANS-Q-003 |
| BR-004 | Invalid input returns HTTP 400 with a clear message. | ANS-Q-003 |
| BR-005 | When no notes exist, the list view shows an empty-state message. | ANS-Q-007 (default approved) |
| BR-006 | Deleting a note requires user confirmation. | ANS-Q-004 (default approved) |
| BR-007 | Viewing, updating or deleting a note that does not exist returns HTTP 404. | ANS-Q-007 (default approved) |
| BR-008 | A note has only a title and a description. No timestamps or other attributes. | ANS-Q-008 (default approved), ANS-A-002 |

## 8. Constraints

| ID | Constraint | Source |
|----|-----------|--------|
| CON-001 | Single-user, local application. | SRC: Project Constraints |
| CON-002 | No authentication or registration. | SRC: Project Constraints |
| CON-003 | No note sharing. | SRC: Project Constraints |
| CON-004 | No file or image attachments. | SRC: Project Constraints |
| CON-005 | No cloud synchronization. | SRC: Project Constraints |
| CON-006 | Initially runs in a local development environment. | SRC: Project Constraints |
| CON-007 | Technology stack: frontend HTML, CSS, JavaScript; backend Java; database H2; build Apache Maven; IDE IntelliJ IDEA; version control Git and GitHub. Keep the existing `pom.xml` Java release (26) and the existing H2, JUnit and Gson versions. Dependency or structure changes other than CON-008 need further human approval (project rule). **Update 2026-12-10 (user decision, typed in the main session after design review 1: "boot 4, yes, update the code if required, keep all automation test no manual"):** Spring Boot 4.x with Boot-managed versions, including JUnit 6, replaces the "keep the existing JUnit version" part of this constraint. The Java release (26), H2 and Gson versions are kept. No manual tests. | SRC: Technology Stack; CLAUDE.md; ANS-Q-010 |
| CON-008 | Human-approved: the application is a Spring Boot application, and Spring Boot dependencies may be added to `pom.xml`. The Java release is not changed. The architect must verify that the chosen Spring Boot version supports Java 26 and must escalate to the user if it does not. Approved by the user directly at Gate 1 on 2026-12-10. **Update 2026-12-10 (user decision, typed in the main session after design review 2: "use playwright and continue"):** a Playwright for Java test-scope dependency, including its browser download, is approved. The actual `pom.xml` change, including the explicit version, still needs approval at Gate 2. The outcome of the Java 26 check is recorded in the architecture (A1.1): official JDK 26 support is unconfirmed. | ANS-Q-010; `state.json` approvals.gate1_note |

## 9. Dependencies

- H2 database (SRC: Technology Stack), existing version 2.5.252.
- Apache Maven build (SRC: Technology Stack).
- Spring Boot dependencies, to be added to `pom.xml` (CON-008). The version is chosen by the architect after the Java 26 check.
- Existing `pom.xml` as observed: `maven.compiler.release` 26, H2 2.5.252, Gson 2.15.0, JUnit Jupiter 5.14.4. These are kept (CON-007).
- Latest stable Chrome, Edge or Firefox on desktop to use the UI (REQ-013).

## 10. Acceptance Criteria

| Req | Acceptance check |
|-----|------------------|
| REQ-001 | Given a non-blank title of at most 100 characters and a non-blank description of at most 1000 characters, creating a note stores it, and it then appears in the notes list with that title and description. |
| REQ-002 | All saved notes are shown in the list. With zero notes, the list view shows an empty-state message and no error. |
| REQ-003 | Selecting an existing note shows its title and description. Requesting a nonexistent note returns HTTP 404. |
| REQ-004 | Changing the title or description with valid values and saving shows the changed values on later viewing. Updating a nonexistent note returns HTTP 404. An update with invalid values is rejected as in REQ-006 and the stored note is unchanged. |
| REQ-005 | The user is asked to confirm before deletion. If the user cancels, the note remains. After confirmed deletion, the note no longer appears in the list or detail view. Deleting a nonexistent note returns HTTP 404. |
| REQ-006 | Each of the following is rejected with HTTP 400 and a message naming the invalid field, and nothing is stored or changed: missing title; missing description; blank or whitespace-only title; blank or whitespace-only description; title of 101 characters; description of 1001 characters. A title of exactly 100 characters and a description of exactly 1000 characters are accepted. |
| REQ-007 | Notes created before the application is stopped and restarted are present after restart. |
| REQ-008 | Qualitative review at code review and verification: the UI offers list, create, view, edit and delete actions on the single page without needing instructions. No numeric threshold exists. |
| REQ-009 | Create, list, view, update and delete each complete within 2 seconds on a local run, shown by an executed test or recorded timing. |
| REQ-010 | The REQ-006 invalid inputs and malformed requests produce HTTP 400 with a message, a missing note produces HTTP 404, and the application keeps running and serves a following valid request. |
| REQ-011 | Qualitative review at code review: code is organised into separate modules or layers with distinct responsibilities. No numeric threshold exists. |
| REQ-012 | A note is changed or removed only by an explicit update or delete action, and delete requires confirmation (REQ-005). |
| REQ-013 | Create, list, view, update and delete work in the latest stable Chrome, Edge and Firefox on desktop. Any browser not run is recorded as a skipped check. |

## 11. Assumptions

All accepted by the user at Gate 1 (ANS-A-001 to ANS-A-005).

| ID | Assumption | Basis |
|----|-----------|-------|
| A-001 | The source page "Notes Application" is the complete requirement source for this run. The eight sibling pages and any User Stories pages were not read. | Source index scope control |
| A-002 | Notes are plain text with a title and a description only. No other attributes. | Page lists only title and description; ANS-Q-008 |
| A-003 | Java, Maven and H2 versions come from the existing `pom.xml`. | CLAUDE.md Java and Maven Rules |
| A-004 | "Common operations" in REQ-009 means create, list, view, update and delete. | Interpretation, accepted |
| A-005 | "Unintended" in REQ-012 means accidental or invalid operations, not malicious actors. | Interpretation, accepted |

## 12. Open Questions

All closed at Gate 1.

| ID | Question | Resolution |
|----|----------|------------|
| Q-001 | Scope of this run | Closed: new build; whole "Notes Application" page. |
| Q-002 | Mandatory fields | Closed: title and description both mandatory (BR-001). |
| Q-003 | Validation rules and errors | Closed: not blank or whitespace-only; title max 100, description max 1000; HTTP 400 with clear message (BR-002 to BR-004). |
| Q-004 | Mechanism for REQ-012 | Closed: delete confirmation (BR-006). |
| Q-005 | Browsers | Closed: latest Chrome, Edge, Firefox (REQ-013). |
| Q-006 | Measurable criteria for "simple" and "modular" | Closed under the default approval: no numeric criteria; reviewed qualitatively (REQ-008, REQ-011). See note in section 14. |
| Q-007 | Empty list and missing note behaviour | Closed: empty-state message; HTTP 404 (BR-005, BR-007). |
| Q-008 | Other note attributes | Closed: none, no timestamps (BR-008). |
| Q-009 | Story IDs and priorities | Closed: none; no story IDs. |
| Q-010 | Keep `pom.xml` versions | Closed: keep Java 26, H2, JUnit, Gson; add Spring Boot (CON-008). |

No open questions remain. The Spring Boot and Java 26 compatibility check is an architect task (CON-008), not an open requirement question.

## 13. Source Traceability

| Requirement | Source |
|-------------|--------|
| REQ-001 | SRC Functional Scope 1; ANS-Q-002 |
| REQ-002 | SRC Functional Scope 2, Objectives; ANS-Q-007 |
| REQ-003 | SRC Functional Scope 3 |
| REQ-004 | SRC Functional Scope 4, Objectives |
| REQ-005 | SRC Functional Scope 5, Objectives; ANS-Q-004 |
| REQ-006 | SRC Functional Scope 6, Objectives; ANS-Q-002, ANS-Q-003 |
| REQ-007 | SRC Functional Scope 7, Objectives, Technology Stack |
| REQ-008 | SRC NFR (Usability) |
| REQ-009 | SRC NFR (Performance) |
| REQ-010 | SRC NFR (Reliability); ANS-Q-003, ANS-Q-007 |
| REQ-011 | SRC NFR (Maintainability) |
| REQ-012 | SRC NFR (Data integrity); ANS-Q-004 |
| REQ-013 | SRC NFR (Compatibility); ANS-Q-005 |
| BR-001 to BR-004 | ANS-Q-002, ANS-Q-003 |
| BR-005 to BR-008 | ANS-Q-004, ANS-Q-007, ANS-Q-008 (defaults approved) |
| CON-001 to CON-006 | SRC Project Constraints |
| CON-007 | SRC Technology Stack; CLAUDE.md; ANS-Q-010 |
| CON-008 | ANS-Q-010; state.json approvals.gate1_note |

## 14. Notes

- The Gate 1 answers did not give numeric criteria for Q-006. REQ-008 and REQ-011 therefore stay qualitative, as the approved defaults imply. Raise a question if the user wants measurable criteria.
- The empty-state message wording and the exact confirmation UI are not specified. They are design choices for the architect and must satisfy BR-005 and BR-006.

## Approval

- Status: approved
- Approval date: 2026-12-10
- Approved by: user (direct), Gate 1
- Counts: 7 functional requirements, 6 non-functional requirements, 8 business rules, 8 constraints, 0 open questions

---

## Addendum: run 20261215-023242 (duplicate protection)

Run 20261215-023242 (Gate 1 approved 2026-12-15) used run-scoped IDs REQ-001 to REQ-034 derived from user stories US-001 to US-005; they are not the IDs above (decision Q-008). The baseline requirements above remain valid. One baseline gap is now covered: run REQ-005 (a repeated create submission shall not create a duplicate note; a retry after a lost response returns the original note, and the same key with different content is rejected with 409). Also changed by that run: the list shows titles only (REQ-007 of that run) and the client-side search box was removed. Full text and crosswalk: `docs/runs/20261215-023242/01-requirements.md`.
