---
run_id: "20261215-023242"
stage: requirements-analysis
agent: requirements-analyst
status: submitted
approval: pending (Gate 1 not yet given)
inputs:
  - docs/runs/20261215-023242/01-source-index.md
created: "2026-12-15"
---

# Requirements: Notes Application (run 20261215-023242)

Status: **submitted, pending Gate 1 approval.** Not approved. Root `requirements.md` (run 20261210-140013) is untouched and remains the approved baseline until the user decides otherwise.

Sources: Confluence pages read in the ingest stage (see `01-source-index.md`). Abbreviations: PAR = parent page "Notes Application" (4194305); US-001..US-005 = story pages 8355841, 8552449, 8355867, 8355875, 8355883; "AC n" = acceptance criterion n on that page. Nothing here comes from elsewhere except the baseline remarks in section 3, which are marked BASELINE and are not requirements.

## 1. Project Overview

A lightweight, single-user, local, web-based application to create, view, update and delete personal notes (title and description), with input validation and persistent storage in H2 (PAR). Five user stories are in scope: US-001 Create, US-002 View All, US-003 Update, US-004 Delete, US-005 Validate Input.

## 2. Scope

In scope: US-001..US-005 acceptance criteria (REQ-001..REQ-028) and the parent non-functional requirements (REQ-029..REQ-034), within the constraints in section 8.

Out of scope (PAR constraints): authentication or registration, note sharing, file or image attachments, cloud synchronization, multi-user use.

Not in the source pages and therefore not requirements in this document: timestamps, search, paging, sorting rules, field length limits, HTTP status codes, API contract. They appear only as open questions (section 12).

## 3. Baseline Overlap (confirm at Gate 1)

The user has not said whether this run is a baseline build or an enhancement. This document treats the existing Spring Boot application as the **baseline** (root `requirements.md`, `CHANGELOG.md`, `src/`, run 20261210-140013). Observations, for the user to confirm:

1. **Functional overlap.** The five stories cover the same CRUD and validation behaviour as baseline REQ-001..REQ-007 and BR-001..BR-008. Most requirements below are expected to be already implemented. Whether each is met must be checked by later stages; this stage does not verify code.
2. **ID collision.** Baseline REQ-001..REQ-013 mean different things from REQ-001..REQ-034 here (baseline is organised by parent-page scope, this run by story AC). If both sets live in root documents, IDs would conflict. Gate 1 decision needed: renumber this run's IDs with a prefix (for example `REQ-US-nnn`), supersede the baseline set, or map them. Until decided, IDs here are run-scoped and the crosswalk is in section 13.
3. **Timestamps, search, paging.** The earlier run 20261214-150600 (commit 2232b30, "REQ-002, REQ-003") added note timestamps and server-side search with paging. That work was reverted (PR #5, commit c5b68d2). The `CHANGELOG.md` at HEAD does not list them, and baseline BR-008 says a note has only title and description. The Confluence pages contain **no source** for them. They are therefore excluded here. Decision needed: leave them out, or provide a source story.
4. **Duplicate prevention (REQ-005).** The baseline rebuild removed the `Idempotency-Key` mechanism (CHANGELOG, "Changed"). US-001 AC9 asks for duplicate protection on repeated submission. This may be a gap in the baseline. Not verified here.
5. **Conflicts with baseline values.** Baseline fixed title max 100, description max 1000, HTTP 400/404 codes and a Chrome/Edge/Firefox matrix from user answers at the earlier Gate 1. The Confluence pages state none of these. They are carried as proposed open questions (Q-004, Q-007, Q-008), not as requirements.
6. **Stale story status.** All five stories show "To Do" in Confluence although the baseline implements most of the behaviour.
7. **Technology.** PAR lists a Java backend with no framework. The baseline uses Spring Boot 4.2.0 on Java release 26, approved earlier (baseline CON-008). Stack and dependency changes need fresh human approval (CLAUDE.md); none are proposed here.

## 4. User Roles

- User: the single local user who manages their own notes (PAR: single-user local application). No other roles; no authentication.

## 5. Functional Requirements (28)

| ID | Requirement | Story | Source |
|----|-------------|-------|--------|
| REQ-001 | The application shall provide an option to create a new note, with fields to enter a title and a description. | US-001 | US-001 AC1, AC2, AC3 |
| REQ-002 | When valid title and description are submitted, the application shall save the new note in the H2 database. | US-001 | US-001 AC5, AC8; PAR scope 7 |
| REQ-003 | After successful creation the application shall display a success message. | US-001 | US-001 AC6 |
| REQ-004 | A newly created note shall appear in the notes list. | US-001 | US-001 AC7 |
| REQ-005 | The application shall not create duplicate records because of repeated submission of the same request. "Same request" is undefined (Q-003); acceptance cannot be finalised until answered. | US-001 | US-001 AC9 |
| REQ-006 | The application shall display all saved notes, retrieved from the H2 database. | US-002 | US-002 AC1, AC6 |
| REQ-007 | Each listed note shall display its title, in an organized format. "Organized format" is undefined (Q-005). | US-002 | US-002 AC2, AC3 |
| REQ-008 | The user shall be able to select a note to view its complete details (title and description). | US-002 | US-002 AC4; PAR scope 3 |
| REQ-009 | When no notes exist, the application shall display an appropriate message. Wording is undefined (Q-007). | US-002 | US-002 AC5 |
| REQ-010 | After a note is modified or deleted, the application shall display the updated information. | US-002 | US-002 AC7 |
| REQ-011 | The application shall provide an Edit option for existing notes. | US-003 | US-003 AC1 |
| REQ-012 | When editing, the application shall display the selected note's existing title and description. | US-003 | US-003 AC2 |
| REQ-013 | The user shall be able to modify the title and the description of a note. | US-003 | US-003 AC3, AC4 |
| REQ-014 | The application shall save valid updated information in the database. | US-003 | US-003 AC6; PAR scope 4, 7 |
| REQ-015 | After a successful update the application shall display a success message. | US-003 | US-003 AC7 |
| REQ-016 | Updated information shall appear in the notes list. | US-003 | US-003 AC8 |
| REQ-017 | If the note requested for update does not exist, the application shall display an appropriate error. Error form is undefined (Q-006). | US-003 | US-003 AC9 |
| REQ-018 | The application shall provide a Delete option for existing notes. | US-004 | US-004 AC1 |
| REQ-019 | The application shall request confirmation before deleting a note. | US-004 | US-004 AC2 |
| REQ-020 | When the user confirms, the application shall delete the note: it is removed from the H2 database and no longer appears in the notes list. | US-004 | US-004 AC3, AC6, AC7 |
| REQ-021 | When the user cancels deletion, the note shall remain unchanged. | US-004 | US-004 AC4 |
| REQ-022 | After successful deletion the application shall display a success message. | US-004 | US-004 AC5 |
| REQ-023 | Attempts to delete a nonexistent note shall be handled appropriately. Handling is undefined (Q-006). | US-004 | US-004 AC8 |
| REQ-024 | The title and the description shall each be non-empty. This applies on create and on update. | US-005 (also US-001, US-003) | US-005 AC1, AC2; US-001 AC4; US-003 AC5 |
| REQ-025 | The application shall reject title or description input consisting only of whitespace. | US-005 | US-005 AC3 |
| REQ-026 | The application shall display validation messages for missing mandatory fields. Wording is undefined (Q-007). | US-005 | US-005 AC4 |
| REQ-027 | Invalid notes shall not be saved, and an invalid update shall not overwrite existing valid information. | US-005 (also US-003) | US-005 AC5, AC6; US-003 AC10 |
| REQ-028 | The user shall be able to correct invalid information and submit it again. | US-005 | US-005 AC7 |

De-duplication: US-005 AC5/AC6 repeat US-001 AC4, US-003 AC5 and AC10; they are merged into REQ-024 and REQ-027 rather than listed twice.

## 6. Non-Functional Requirements (6)

All come from PAR "Non-functional requirements". Measurable criteria exist only for Performance; the others are stated as given and need the answers in section 12 to become testable.

| ID | Category | Requirement | Source |
|----|----------|-------------|--------|
| REQ-029 | Usability | The interface shall be simple and user-friendly. No measurable criterion in the source (Q-009). | PAR NFR Usability |
| REQ-030 | Performance | Common operations shall complete within 2 seconds under normal local usage. "Common operations" is taken to mean create, list, view, update and delete (A-004). | PAR NFR Performance |
| REQ-031 | Reliability | The application shall handle invalid input without crashing, and shall keep serving later valid requests. | PAR NFR Reliability; US-005 AC8 |
| REQ-032 | Maintainability | The code shall follow modular coding practices. No measurable criterion in the source (Q-009). | PAR NFR Maintainability |
| REQ-033 | Data integrity | The application shall prevent unintended modification or deletion of notes. Mechanism in the stories: delete confirmation (REQ-019) and no overwrite on invalid update (REQ-027). | PAR NFR Data Integrity; US-004 AC2; US-003 AC10 |
| REQ-034 | Compatibility | The application shall support modern desktop web browsers. Browser list undefined (Q-010). | PAR NFR Compatibility |

## 7. Business Rules

Derived directly from the story text; no rule is added beyond the sources.

| ID | Rule | Source |
|----|------|--------|
| BR-001 | Title and description are both mandatory for a note. | US-001 AC4; US-005 AC1, AC2 |
| BR-002 | A value containing only whitespace is treated as empty. | US-005 AC3 |
| BR-003 | A note is deleted only after the user confirms. | US-004 AC2, AC3, AC4 |
| BR-004 | An invalid update never replaces the stored valid note. | US-003 AC10; US-005 AC6 |

## 8. Constraints

| ID | Constraint | Source |
|----|-----------|--------|
| CON-001 | Single-user local application. | PAR |
| CON-002 | No authentication or registration. | PAR |
| CON-003 | No note-sharing functionality. | PAR |
| CON-004 | No file or image attachments. | PAR |
| CON-005 | No cloud synchronization. | PAR |
| CON-006 | Initially runs in a local development environment. | PAR |
| CON-007 | Stack as stated on PAR: HTML, CSS, JavaScript frontend; Java backend; H2; Maven; IntelliJ IDEA; Git and GitHub. The existing `pom.xml` is inspected before any change; no change of Java release, dependencies or structure without human approval (CLAUDE.md). | PAR; CLAUDE.md |

## 9. Dependencies

- H2 database (PAR). Storage mode (file or in-memory) is open (Q-004).
- Apache Maven build (PAR).
- Cross-story: REQ-010 depends on REQ-014..REQ-016 and REQ-020; REQ-027 spans US-003 and US-005; REQ-004 and REQ-016 depend on REQ-006.
- Existing application and `pom.xml` (baseline), if baseline treatment is confirmed.

## 10. Acceptance Criteria

Story ACs are the primary criteria; they are the numbered lists in the source pages and are cited in the Source column of section 5. Testable restatement:

| Req | Acceptance check |
|-----|------------------|
| REQ-001 | A create option exists and accepts a title and a description. |
| REQ-002 | A valid submission stores one record, confirmed by reading it back from H2. |
| REQ-003 | A success message is shown after a valid create. |
| REQ-004 | The created note is present in the list after create. |
| REQ-005 | Submitting the same create request repeatedly yields no extra record. "Same request" to be defined (Q-003). |
| REQ-006 | With N saved notes, N are listed, read from H2. |
| REQ-007 | Each list entry shows its title; ordering/format per Q-005 answer. |
| REQ-008 | Selecting a note shows its title and description. |
| REQ-009 | With zero notes, a message is shown and no error occurs. |
| REQ-010 | After an update or delete, the list shows current data without manual data repair. |
| REQ-011 | An Edit option exists for each existing note. |
| REQ-012 | The edit view is pre-filled with the stored title and description. |
| REQ-013 | Title and description can both be changed. |
| REQ-014 | A valid edit is stored; reloading shows the new values. |
| REQ-015 | A success message is shown after a valid update. |
| REQ-016 | The list shows the updated values. |
| REQ-017 | Updating a nonexistent note shows an error and changes nothing. Form per Q-006. |
| REQ-018 | A Delete option exists for each existing note. |
| REQ-019 | A confirmation is requested before any deletion. |
| REQ-020 | After confirm, the note is absent from the list and from H2. |
| REQ-021 | After cancel, the note is unchanged. |
| REQ-022 | A success message is shown after confirmed deletion. |
| REQ-023 | Deleting a nonexistent note does not crash and gives a defined response. Form per Q-006. |
| REQ-024 | Empty title, and empty description, each rejected on create and on update. |
| REQ-025 | Whitespace-only title, and whitespace-only description, each rejected. |
| REQ-026 | A validation message is shown for each missing mandatory field. |
| REQ-027 | After an invalid create, no record is added; after an invalid update, the stored note is identical to before. |
| REQ-028 | After a rejected submission, the user can edit the values and submit again successfully. |
| REQ-029 | Qualitative review only unless Q-009 provides a measure. |
| REQ-030 | Each of create, list, view, update, delete completes in under 2 seconds on a local run, shown by an executed test or recorded timing. |
| REQ-031 | Invalid inputs from REQ-024/025 and malformed requests leave the application running, and a following valid request succeeds. |
| REQ-032 | Qualitative review at code review unless Q-009 provides a measure. |
| REQ-033 | A note changes or disappears only through an explicit update or delete; delete needs confirmation. |
| REQ-034 | Core operations work in the browsers named at Q-010; any browser not run is recorded as skipped. |

## 11. Assumptions

| ID | Assumption | Basis |
|----|-----------|-------|
| A-001 | The six fetched Confluence pages are the complete requirement source for this run. | Source index |
| A-002 | The existing Spring Boot application is the baseline for this run (user has not confirmed). | Task instruction; repository state |
| A-003 | A note has a title and a description only; no other fields are required by the sources. | Story pages |
| A-004 | "Common operations" in REQ-030 means create, list, view, update and delete. | Interpretation |
| A-005 | "Unintended" in REQ-033 means accidental or invalid operations, not malicious actors. | Interpretation (as in baseline A-005) |
| A-006 | The list shows titles; whether a description preview is allowed is undecided (Q-005). | US-002 AC2 vs AC4 |
| A-007 | Java, Maven and H2 versions come from the existing `pom.xml`. | CLAUDE.md |

A-004, A-005 and A-006 are interpretations awaiting user confirmation.

## 12. Open Questions

Q-001 to Q-007 are the seven questions from the source index (same order). Q-008 to Q-010 are added by this analysis. Gate 1 cannot be passed cleanly until Q-001 is answered.

| ID | Question | Affects | Blocking? |
|----|----------|---------|-----------|
| Q-001 | Baseline build or enhancement to the existing application? (Section 3.) | Scope, ID scheme, root documents, all | Yes |
| Q-002 | Do the earlier timestamps and search with paging stay in scope? If yes, a source story is needed. | Scope, REQ set | Yes (scope) |
| Q-003 | What is a "duplicate" for US-001 AC9: repeated identical submission (double-click/retry), or also identical content? | REQ-005 | Yes for REQ-005 |
| Q-004 | Maximum length of title and description? H2 storage: file-based persistent or in-memory? (Source index Q4 and Q6 merged here as storage detail.) | REQ-002, REQ-024, REQ-025, PAR "persistent" | No (proposed baseline values 100/1000 and file-based, to confirm) |
| Q-005 | Required ordering and format of the list (US-002 AC3)? May the list show a description preview? | REQ-007 | No (analyst default: any consistent order, title only) |
| Q-006 | What is "appropriate" for a nonexistent note on update and delete (UI message, HTTP status)? | REQ-017, REQ-023 | No |
| Q-007 | Any required wording for success, error, validation and empty-state messages, or is analyst discretion acceptable? | REQ-003, 009, 015, 022, 026 | No |
| Q-008 | Should IDs be renumbered with a prefix or supersede baseline REQ-001..013 to avoid collision? | Traceability | Yes (decision) |
| Q-009 | Are measurable criteria wanted for Usability and Maintainability, or qualitative review acceptable? | REQ-029, REQ-032 | No |
| Q-010 | Which browsers define "modern desktop web browsers" (baseline used latest Chrome, Edge, Firefox)? | REQ-034 | No |

Note on the source index list: its Q4 (lengths) and Q6 (H2 mode) are grouped into Q-004 and its Q5 to Q-005, Q7 to Q-007, and the "appropriate handling" ambiguity became Q-006. Sequence therefore differs from the source index numbering by design; the seven topics are all covered.

## 13. Source Traceability

| Requirement | Story / parent source | Baseline crosswalk (root requirements.md, informational) |
|-------------|----------------------|----------------------------------------------------------|
| REQ-001..005 | US-001 AC1-9 (AC4 also in REQ-024) | baseline REQ-001, REQ-006, REQ-007; no baseline equivalent for REQ-005 (idempotency removed) |
| REQ-006..010 | US-002 AC1-7 | baseline REQ-002, REQ-003, BR-005 |
| REQ-011..017 | US-003 AC1-9 | baseline REQ-004, BR-007 |
| REQ-018..023 | US-004 AC1-8 | baseline REQ-005, BR-006, BR-007 |
| REQ-024..028 | US-005 AC1-8; US-001 AC4; US-003 AC5, AC10 | baseline REQ-006, BR-001..BR-004 |
| REQ-029 | PAR NFR Usability | baseline REQ-008 |
| REQ-030 | PAR NFR Performance | baseline REQ-009 |
| REQ-031 | PAR NFR Reliability; US-005 AC8 | baseline REQ-010 |
| REQ-032 | PAR NFR Maintainability | baseline REQ-011 |
| REQ-033 | PAR NFR Data Integrity | baseline REQ-012 |
| REQ-034 | PAR NFR Compatibility | baseline REQ-013 |
| CON-001..007 | PAR constraints and stack; CLAUDE.md | baseline CON-001..008 |

Story AC coverage: every AC of US-001 (9), US-002 (7), US-003 (10), US-004 (8) and US-005 (8) maps to at least one requirement above.

## Approval

- Status: approved (Gate 1, 2026-12-15, user instruction "Approve Gate 1, use defaults for the rest")
- Gate 1: APPROVED. Open questions resolved by user-approved defaults, see section 14
- Counts: 28 functional requirements, 6 non-functional requirements, 4 business rules, 7 constraints, 10 open questions (4 blocking or decision-needed: Q-001, Q-002, Q-003, Q-008), 7 assumptions
- Next agent after Gate 1: `architect`

## 14. Gate 1 Resolutions (user-approved defaults)

The user approved Gate 1 and instructed "use defaults for the rest". Defaults applied as stated in this document and the analysis:

| Item | Resolution |
|------|-----------|
| Q-001 | Existing Spring Boot application is the baseline; this run closes gaps/changes against it (A-002 confirmed) |
| Q-002 | Timestamps and search/paging are out of scope (no source story) |
| Q-003 | "Duplicate" = repeated submission of the same create request (double-click/retry). Identical content in separate deliberate submissions is not blocked |
| Q-004 | Title max 100, description max 1000 characters; H2 file-based persistent |
| Q-005 | Any consistent order; list shows title only |
| Q-006 | Nonexistent note on update/delete: clear error message in UI, HTTP 404 from the API, no crash, no change |
| Q-007 | Message wording at implementer's discretion, clear and consistent |
| Q-008 | IDs stay run-scoped (REQ-001..034 for this run); baseline crosswalk in section 13; root documents updated only at release |
| Q-009 | Qualitative review acceptable for usability and maintainability |
| Q-010 | Latest Chrome, Edge and Firefox; any not run is recorded as skipped |
| A-004..A-006 | Confirmed as written |
