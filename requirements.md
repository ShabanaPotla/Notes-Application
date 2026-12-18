---
run_id: "20261218-115807"
stage: requirements-analysis
agent: requirements-analyst
status: approved
approval: "Gate 1 approved by user 2026-12-18 (relayed by coordinator): accept all defaults and approve"
inputs:
  - docs/runs/20261218-115807/01-source-index.md
  - docs/runs/20261218-115807/02-analysis.md
iteration: 2
created: "2026-12-18"
updated: "2026-12-18 (orchestrator: recorded user answers to Q-001, Q-002, Q-003, Q-008)"
---

# Requirements: Notes Application (run 20261218-115807)

Status: **approved at Gate 1 by the user on 2026-12-18 (iteration 2; all proposed defaults accepted, including RB-Q1..RB-Q6 and Q-004..Q-013).** Root `requirements.md` and earlier runs are not modified.

Abbreviations: PAR = parent page "Notes Application" (4194305), context only. US-001..US-005 = story pages 8355841, 8552449, 8355867, 8355875, 8355883. "AC n" = acceptance criterion n on that page. Priority: P1 = story priority High, P2 = story priority Medium (from the Confluence pages). Every requirement below comes from these pages. Items not in the pages are only assumptions (section 10) or open questions (section 11).

## 1. Project Overview

A lightweight, single-user, local, web-based application to create, view, update and delete personal notes, each with a title and a description, with input validation and persistent storage in the H2 database (PAR). Five user stories are in scope: US-001 Create a New Note, US-002 View All Notes, US-003 Update an Existing Note, US-004 Delete an Existing Note, US-005 Validate Note Input.

The repository already contains an implemented notes application. **User answer (2026-12-18, Q-001): this run is a REBUILD, not an enhancement.** The requirements below are rebuilt from the Confluence pages; the existing `src/` is not treated as the baseline that satisfies them. What "rebuild" means for the existing code, and the safeguards that apply, are in section 9a. Some of the 9a questions still need an answer.

## 2. Scope

- US-001..US-005 acceptance criteria: REQ-001..REQ-028.
- PAR functional scope items 1-7 (covered by REQ-001..REQ-028).
- PAR non-functional requirements: REQ-029..REQ-034.
- Within PAR constraints (section 8).

## 3. Out of Scope

From PAR constraints:
- Authentication and registration.
- Note sharing.
- File or image attachments.
- Cloud synchronization.
- Multi-user use.

Excluded by the user (2026-12-18, Q-002 answer: "no search, no timestamps/timeline, no paging, list shows title only"):
- Note timestamps and any timeline (created/updated dates).
- Search and filtering.
- Paging.
- Showing anything other than the title in the notes list (the description is shown only in the note details, REQ-008).

Also not in the source pages, so not requirements in this run:
- Fields other than title and description.
- Changes to technology stack, Java release or dependencies.

## 4. Users and Roles

- User: the single local user who manages their own notes (PAR: single-user local application, no authentication). No other roles.

## 5. Functional Requirements

| ID | Requirement | Priority | Acceptance Criteria | Source |
|---|---|---|---|---|
| REQ-001 | The application shall provide an option to create a new note, with fields to enter a title and a description. | P1 | A create option exists; it accepts a title and a description. | US-001 AC1, AC2, AC3 |
| REQ-002 | When a valid title and description are submitted, the application shall save the new note in the H2 database. | P1 | A valid submission stores exactly one record, confirmed by reading it back from H2. | US-001 AC5, AC8; PAR scope 7 |
| REQ-003 | After successful creation the application shall display a success message. | P1 | A success message is shown after a valid create and not after a rejected one. | US-001 AC6 |
| REQ-004 | A newly created note shall appear in the notes list. | P1 | After create, the list contains the new note's title. | US-001 AC7 |
| REQ-005 | The application shall not create duplicate records because of repeated submission of the same request. | P1 | Submitting the same create request more than once (double-click, retry) results in one stored note. A deliberately new submission with identical content is allowed (Q-003, user accepted default 2026-12-18). | US-001 AC9 |
| REQ-006 | The application shall display all saved notes, retrieved from the H2 database. | P1 | With N notes stored, N entries are listed, read from H2. | US-002 AC1, AC6; PAR scope 2 |
| REQ-007 | Each listed note shall display its title, and the notes shall be displayed in an organized format. | P1 | Each list entry shows the note's title only (Q-002, user 2026-12-18); order and layout are consistent between loads (order per Q-005). | US-002 AC2, AC3 |
| REQ-008 | The user shall be able to select a note to view its complete details (title and description). | P1 | Selecting a list entry shows that note's full title and description. | US-002 AC4; PAR scope 3 |
| REQ-009 | When no notes exist, the application shall display an appropriate message. | P1 | With zero notes, an empty-state message is shown and no error occurs. | US-002 AC5 |
| REQ-010 | After a note is modified or deleted, the application shall display the updated information. | P1 | After update, the list and details show the new values; after delete, the note is gone, without manual reload of data. | US-002 AC7 |
| REQ-011 | The application shall provide an Edit option for existing notes. | P1 | An Edit option is available for each existing note. | US-003 AC1 |
| REQ-012 | When editing, the application shall display the selected note's existing title and description. | P1 | The edit form is pre-filled with the stored title and description. | US-003 AC2 |
| REQ-013 | The user shall be able to modify the title and the description of a note. | P1 | Both fields can be changed in the edit form. | US-003 AC3, AC4 |
| REQ-014 | The application shall save valid updated information in the database. | P1 | After a valid update, reading the note from H2 returns the new values. | US-003 AC6; PAR scope 4, 7 |
| REQ-015 | After a successful update the application shall display a success message. | P1 | A success message is shown after a valid update and not after a rejected one. | US-003 AC7 |
| REQ-016 | Updated information shall appear in the notes list. | P1 | After update, the list shows the new title. | US-003 AC8 |
| REQ-017 | If the note requested for update does not exist, the application shall display an appropriate error. | P1 | Updating a nonexistent note shows an error, does not crash, and changes no data (form per Q-009). | US-003 AC9 |
| REQ-018 | The application shall provide a Delete option for existing notes. | P2 | A Delete option is available for each existing note. | US-004 AC1; PAR scope 5 |
| REQ-019 | The application shall request confirmation before deleting a note. | P2 | Choosing Delete asks for confirmation before any deletion. | US-004 AC2 |
| REQ-020 | When the user confirms, the application shall delete the note, removing its record from the H2 database so it no longer appears in the notes list. | P2 | After confirm, the note is absent from the list and from H2. | US-004 AC3, AC6, AC7 |
| REQ-021 | When the user cancels deletion, the note shall remain unchanged. | P2 | After cancel, the note's stored title and description are identical to before. | US-004 AC4 |
| REQ-022 | After successful deletion the application shall display a success message. | P2 | A success message is shown after a confirmed deletion. | US-004 AC5 |
| REQ-023 | The application shall handle attempts to delete a nonexistent note appropriately. | P2 | Deleting a nonexistent note does not crash, changes no other data, and gives a defined response (form per Q-009). | US-004 AC8 |
| REQ-024 | The title and the description shall each be mandatory and non-empty, on create and on update. | P1 | An empty title, and separately an empty description, are each rejected on create and on update. | US-005 AC1, AC2; US-001 AC4; US-003 AC5; PAR scope 6 |
| REQ-025 | The application shall reject title or description input consisting only of whitespace. | P1 | A whitespace-only title, and separately a whitespace-only description, are each rejected on create and on update. | US-005 AC3 |
| REQ-026 | The application shall display validation messages for missing mandatory fields. | P1 | For each missing or blank field, a validation message identifying that field is shown. | US-005 AC4 |
| REQ-027 | Invalid notes shall not be saved, and an invalid update shall not overwrite existing valid information. | P1 | After an invalid create, the note count is unchanged; after an invalid update, the stored note is identical to before. | US-005 AC5, AC6; US-003 AC10 |
| REQ-028 | The user shall be able to correct invalid information and submit it again. | P1 | After a rejected submission, the entered values remain editable and a corrected submission succeeds. | US-005 AC7 |

De-duplication: US-005 AC5/AC6 repeat US-001 AC4 and US-003 AC5/AC10 and are merged into REQ-024 and REQ-027. US-005 AC8 is covered by REQ-031.

## 6. Non-Functional Requirements

Priority is not stated on PAR for NFRs; shown as "not stated".

| ID | Requirement | Priority | Measurement / Acceptance Criteria | Source |
|---|---|---|---|---|
| REQ-029 | Usability: the interface shall be simple and user-friendly. | not stated | No measurable target in source. Proposed: qualitative review at design and code review (Q-012). | PAR NFR Usability |
| REQ-030 | Performance: common operations shall complete within 2 seconds under normal local usage. | not stated | Each of create, list, view, update, delete completes in under 2 seconds on a local run, shown by an executed test or recorded timing (A-004). | PAR NFR Performance |
| REQ-031 | Reliability: the application shall handle invalid input without crashing. | not stated | After each invalid input in REQ-024/REQ-025 and a malformed request, the application keeps running and a following valid request succeeds. | PAR NFR Reliability; US-005 AC8 |
| REQ-032 | Maintainability: the code shall follow modular coding practices. | not stated | No measurable target in source. Proposed: qualitative review at code review (Q-012). | PAR NFR Maintainability |
| REQ-033 | Data integrity: the application shall prevent unintended modification or deletion of notes. | not stated | A note changes only through a valid update and is removed only through a confirmed delete (REQ-019, REQ-021, REQ-027) (A-005, Q-013). | PAR NFR Data Integrity; US-004 AC2; US-003 AC10 |
| REQ-034 | Compatibility: the application shall support modern desktop web browsers. | not stated | Core operations work in the browsers fixed by Q-010; any browser not executed is recorded as skipped. | PAR NFR Compatibility |

## 7. Business Rules

| ID | Rule | Source |
|---|---|---|
| BR-001 | Title and description are both mandatory for a note. | US-001 AC4; US-005 AC1, AC2 |
| BR-002 | A value containing only whitespace is treated as empty. | US-005 AC3 |
| BR-003 | A note is deleted only after the user confirms. | US-004 AC2, AC3, AC4 |
| BR-004 | An invalid update never replaces the stored valid note. | US-003 AC10; US-005 AC6 |

No other business rules are stated in the sources.

## 8. Constraints

| ID | Constraint | Source |
|---|---|---|
| CON-001 | Single-user local application. | PAR |
| CON-002 | No authentication or registration. | PAR |
| CON-003 | No note-sharing functionality. | PAR |
| CON-004 | No file or image attachments. | PAR |
| CON-005 | No cloud synchronization. | PAR |
| CON-006 | Initially runs in a local development environment. | PAR |
| CON-007 | Stack per PAR: HTML, CSS, JavaScript frontend; Java backend; H2; Apache Maven; IntelliJ IDEA; Git and GitHub. Inspect existing `pom.xml` before any change; no change of Java release, dependencies or project structure without human approval. | PAR; CLAUDE.md |

## 9. Dependencies

- H2 database (PAR); storage mode per Q-006.
- Apache Maven build (PAR); versions from the existing `pom.xml`.
- Cross-requirement: REQ-004, REQ-010 and REQ-016 depend on REQ-006; REQ-010 depends on REQ-014 and REQ-020; REQ-027 spans US-003 and US-005; REQ-033 relies on REQ-019, REQ-021 and REQ-027.
- Rebuild (Q-001, user 2026-12-18): this run does not depend on the existing `src/` application logic to meet any REQ. The rebuild still depends on the existing project frame: `pom.xml` (Java release, dependencies, plugins), the Maven layout and the existing package conventions. These stay unchanged unless the user approves a change (CON-007, section 9a).
- Duplicate-safe create (REQ-005) must be implemented again in the rebuilt code. It is not assumed from the existing `create_request` mechanism.

## 9a. Rebuild Scope and Safeguards (added after Q-001 = REBUILD)

What "rebuild" means here (orchestrator interpretation, NOT yet confirmed by the user, see RB-Q1..RB-Q6):
- The application code under `src/main/java` (model, repository, service, controller, validation), `src/main/resources` (schema, static UI files) and `src/test/java` is reimplemented to satisfy REQ-001..REQ-034. Whether existing files are rewritten in place or replaced by new files is decided at Architecture and Planning, and approved at Gate 2.
- No existing file under `src/` may be deleted, overwritten or moved unless the user explicitly approves it. The approved `05-plan.md` must name each such file, and it needs Gate 2 approval before implementation.
- `pom.xml`, the Java release, dependencies, Maven plugins and the project structure (Maven layout, base package) stay unchanged. Any change needs separate explicit user approval (CLAUDE.md; `.claude/rules/java-testing.md`).
- The local H2 data file (`./data/notes-v2`, used by the current app) is user data. It must not be deleted or reset without explicit approval.
- No destructive git operations (reset, force push, branch deletion). Gate 3 still governs any push or PR.

Follow-up questions raised by the rebuild (non-blocking for recording answers; to be settled before or at Gate 1 approval, or deferred to Gate 2 if the user prefers):

| ID | Question | Proposed default |
|---|---|---|
| RB-Q1 | Rewrite in place (same classes and paths, new content) or new classes that replace the old ones, with the old files deleted? | Rewrite in place, keeping the existing package and file layout. Deleting or renaming any file is listed in the plan for Gate 2 approval |
| RB-Q2 | Is the frontend (HTML/CSS/JS under `src/main/resources/static`) also rebuilt, or only the Java backend? | Both are rebuilt, since REQ-001..REQ-028 include UI behaviour |
| RB-Q3 | Are existing tests replaced by new tests traced to REQ IDs, or kept and extended? | New REQ-traced tests replace the existing ones. Existing test files are removed only with Gate 2 approval |
| RB-Q4 | Is the current stack kept (Spring Boot, gson, H2, current Java release per `pom.xml`)? | Kept unchanged (A-006). Changing it would need pom.xml approval |
| RB-Q5 | Must existing notes in the H2 file `./data/notes-v2` survive the rebuild (compatible schema), or may a new database file and schema be used? | Keep compatibility with existing data. If the schema must change, use a new file and leave the old one untouched |
| RB-Q6 | The non-blocking defaults Q-004..Q-013 were partly based on "current repository behaviour". Under a rebuild, do they still apply as target behaviour (title 100 / description 1000, newest first, file-based H2, 404 for not found, Chrome/Edge/Firefox)? | Yes. Apply them as target behaviour for the rebuilt app. The user has not addressed them yet |

## 10. Assumptions

| ID | Assumption | Basis | Marked |
|---|---|---|---|
| A-001 | The six fetched Confluence pages are the complete requirement source for this run. | Source index | default |
| A-002 | REBUILD: the application is reimplemented against REQ-001..REQ-034. The existing `src/` code is not the baseline for meeting requirements. The existing `pom.xml`, Java release, dependencies and project structure are kept, and existing files are deleted or overwritten only with explicit approval (section 9a). | Q-001 user answer 2026-12-18 | user-provided (details in RB-Q1..RB-Q6 pending) |
| A-003 | A note has a title and a description only (plus a system identifier); no other fields are required. | Story pages; REPO `Note` record | default |
| A-004 | "Common operations" in REQ-030 means create, list, view, update and delete. | Interpretation | default |
| A-005 | "Unintended" in REQ-033 means accidental or invalid operations by the local user, not malicious actors. | Interpretation; CON-001, CON-002 | default |
| A-006 | The existing stack (Spring Boot, gson, H2, Maven, current Java release in `pom.xml`) is kept unchanged for the rebuild. | CLAUDE.md; PRIOR D-3 "keep gson" | default (see RB-Q4) |
| A-007 | "View individual note details" (PAR scope 3) is covered by US-002 AC4 (REQ-008); no separate story is needed. | PAR; US-002 | default |

Only A-002 reflects a user answer (Q-001). The other assumptions are not user-confirmed for this run. Decisions from run 20261215-023242 are cited only as proposed defaults.

## 11. Open Questions

Q-001..Q-007 are the seven questions raised by the ingest stage, in the same order. Q-008..Q-013 are added by this analysis.

**User answers recorded 2026-12-18 (user-provided, relayed by the coordinator):**
- Q-001: **REBUILD** (not enhancement). See A-002 and section 9a.
- Q-002: **no search, no timestamps/timeline, no paging; the list shows the title only.**
- Q-003: **proposed default accepted.**
- Q-008: **proposed default accepted.**
- Q-004..Q-013: **not addressed by the user.** The proposed defaults remain proposals (see RB-Q6).

These answers resolve the four Gate 1 blocking questions. They are not approval of this document.

| ID | Question | Affects | Blocks Gate 1? | Proposed default | Impact of default |
|---|---|---|---|---|---|
| Q-001 | Is this run a baseline rebuild or an enhancement to the existing app? | Scope, all REQs, effort | Resolved | ANSWERED by user 2026-12-18: REBUILD (default "enhancement" rejected) | Full reimplementation of the app under section 9a safeguards; follow-ups RB-Q1..RB-Q6 |
| Q-002 | Do earlier-run features absent from the pages (timestamps, search/paging, title-only list) stay in scope? | Scope, REQ-007 | Resolved | ANSWERED by user 2026-12-18: no search, no timestamps/timeline, no paging; list shows title only | No new features beyond the source pages |
| Q-003 | What does "duplicate" mean in US-001 AC9: repeated identical submission, or identical content? | REQ-005 | Resolved | ANSWERED by user 2026-12-18: default accepted. Repeated submission of the same create request (double-click, retry) yields one note, with server-side duplicate-safe create (concept from PRIOR D-1; reimplemented in the rebuild). Identical content submitted deliberately is allowed | No content-based rule |
| Q-004 | Maximum title and description lengths? | REQ-024, REQ-025, REQ-031 | No | Title max 100, description max 1000 characters (REPO `schema.sql`; PRIOR) | Over-length input rejected with a validation message; no schema change |
| Q-005 | Required ordering and format of the notes list (US-002 AC3)? | REQ-007 | No | Newest first (REPO orders by id descending), one entry per note, title only | Matches current UI; no change |
| Q-006 | H2 file-based or in-memory? | REQ-002, REQ-014, REQ-020 | No | File-based for the application (REPO: `jdbc:h2:file:./data/notes-v2`); in-memory only in tests | Data survives restart, satisfying PAR "persistent" |
| Q-007 | Required wording for success, error, validation and empty-state messages? | REQ-003, 009, 015, 017, 022, 023, 026 | No | Implementer's wording, clear and consistent; keep existing UI wording | Tests check presence and field, not exact text |
| Q-008 | Requirement ID scheme: keep REQ-001..REQ-034 aligned with run 20261215-023242, or prefix / supersede root `requirements.md` IDs (REQ-001..REQ-013 with different meanings)? | Traceability, root documents | Resolved | ANSWERED by user 2026-12-18: default accepted. Keep REQ-001..REQ-034 as here (same meaning as run 20261215-023242); root documents updated only at release after Gate 3 | Consistent traceability with latest run |
| Q-009 | What is "appropriate" handling of a nonexistent note on update and delete? | REQ-017, REQ-023 | No | Clear UI error message, HTTP 404 from the API, no crash, no data change (PRIOR) | Matches current REPO behaviour expected by PRIOR tests |
| Q-010 | Which browsers are "modern desktop web browsers"? | REQ-034 | No | Latest Chrome, Edge and Firefox; any not executed recorded as skipped (PRIOR) | Verification may show skipped browsers |
| Q-011 | Are leading/trailing spaces of valid input trimmed before saving, or stored as typed? | REQ-025 | No | Keep current REPO behaviour; architect documents it | No behaviour change |
| Q-012 | Measurable criteria for usability and maintainability, or qualitative review acceptable? | REQ-029, REQ-032 | No | Qualitative review at design and code review (PRIOR) | These two NFRs are not machine-verified |
| Q-013 | Does "prevent unintended modification" need a mechanism beyond validation (e.g. confirm/cancel on edit)? | REQ-033 | No | No new mechanism; covered by REQ-019, REQ-021, REQ-027 | No new UI behaviour |

## 12. Source Traceability

| Requirement ID | Source | Source Section |
|---|---|---|
| REQ-001 | US-001 (8355841); PAR (4194305) | AC1, AC2, AC3; Functional Scope 1 |
| REQ-002 | US-001; PAR | AC5, AC8; Functional Scope 7 |
| REQ-003 | US-001 | AC6 |
| REQ-004 | US-001 | AC7 |
| REQ-005 | US-001 | AC9 |
| REQ-006 | US-002 (8552449); PAR | AC1, AC6; Functional Scope 2 |
| REQ-007 | US-002 | AC2, AC3 |
| REQ-008 | US-002; PAR | AC4; Functional Scope 3 |
| REQ-009 | US-002 | AC5 |
| REQ-010 | US-002 | AC7 |
| REQ-011 | US-003 (8355867) | AC1 |
| REQ-012 | US-003 | AC2 |
| REQ-013 | US-003 | AC3, AC4 |
| REQ-014 | US-003; PAR | AC6; Functional Scope 4, 7 |
| REQ-015 | US-003 | AC7 |
| REQ-016 | US-003 | AC8 |
| REQ-017 | US-003 | AC9 |
| REQ-018 | US-004 (8355875); PAR | AC1; Functional Scope 5 |
| REQ-019 | US-004 | AC2 |
| REQ-020 | US-004 | AC3, AC6, AC7 |
| REQ-021 | US-004 | AC4 |
| REQ-022 | US-004 | AC5 |
| REQ-023 | US-004 | AC8 |
| REQ-024 | US-005 (8355883); US-001; US-003; PAR | US-005 AC1, AC2; US-001 AC4; US-003 AC5; Functional Scope 6 |
| REQ-025 | US-005 | AC3 |
| REQ-026 | US-005 | AC4 |
| REQ-027 | US-005; US-003 | US-005 AC5, AC6; US-003 AC10 |
| REQ-028 | US-005 | AC7 |
| REQ-029 | PAR | NFR Usability |
| REQ-030 | PAR | NFR Performance |
| REQ-031 | PAR; US-005 | NFR Reliability; US-005 AC8 |
| REQ-032 | PAR | NFR Maintainability |
| REQ-033 | PAR; US-004; US-003 | NFR Data Integrity; US-004 AC2; US-003 AC10 |
| REQ-034 | PAR | NFR Compatibility |
| BR-001..BR-004 | US-001, US-003, US-004, US-005 | See section 7 |
| CON-001..CON-007 | PAR; CLAUDE.md | Project Constraints; Technology Stack |

AC coverage check: US-001 AC1-9, US-002 AC1-7, US-003 AC1-10, US-004 AC1-8, US-005 AC1-8 (42 ACs) each map to at least one REQ. PAR Functional Scope 1-7 and all six PAR NFRs are covered.

## 13. Approval

- Status: approved
- User approval: "accept all defaults and approve" (relayed by coordinator)
- Approver: user
- Approval date: 2026-12-18
- Accepted defaults: Q-004..Q-013 and RB-Q1..RB-Q6 as proposed (rewrite in place; frontend rebuilt; REQ-traced tests replace existing ones, removals only with Gate 2 approval; stack unchanged; keep compatibility with ./data/notes-v2; Q-004..Q-013 defaults are target behaviour)
- Counts: 28 functional, 6 non-functional, 4 business rules, 7 constraints, 7 assumptions, 13 open questions plus 6 rebuild follow-ups (RB-Q1..RB-Q6)
- Blocking questions Q-001, Q-002, Q-003, Q-008: answered by the user 2026-12-18 (not an approval of this document)
- Still open: Q-004..Q-013 (proposed defaults, not addressed), RB-Q1..RB-Q6 (rebuild follow-ups)
- Next agent after Gate 1: `architect`
