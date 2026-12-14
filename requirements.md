---
run_id: "20261214-150600"
stage: requirements-analysis
agent: requirements-analyst
status: approved (Gate 1, partial scope)
inputs: [01-source-index.md, 02-analysis.md]
iteration: 1
created: "2026-12-14"
---

# Requirements

## 1. Project Overview
Notes Application is a local-only single-user Spring Boot (Java 26, Maven) web app for creating, viewing, editing, deleting and searching plain-text notes, stored in an H2 file database. This run proposes enhancements to close gaps found by code analysis.

## 2. Scope
Proposed enhancements REQ-001 to REQ-008 below. Existing behavior is baseline and must not regress.

## 3. Out of Scope (proposed)
Multi-user accounts/authentication, remote deployment, attachments, rich text, changing the Java release or Spring Boot version, any Confluence/Jira edits.

## 4. Users and Roles
Single local user (no roles).

## 5. Functional Requirements
| ID | Requirement | Priority | Acceptance Criteria |
|---|---|---|---|
| REQ-001 (DEFERRED) | Search shows a distinct "no matching notes" message when a query matches nothing while notes exist (separate from the "no notes yet" state). | P1 | With notes present and a non-matching query, a no-results message is visible and the empty-state text is not; clearing the query restores the list. Browser test covers it. |
| REQ-002 (APPROVED) | Notes record created and last-updated timestamps, returned by the API and shown in the UI. | P2 | New note has createdAt; update changes updatedAt and not createdAt; existing rows migrate without data loss; API tests cover both. Requires approval to relax the Note field restriction (BR-008). |
| REQ-003 (APPROVED) | List endpoint supports optional server-side query (q) and bounded paging (limit/offset) with backward-compatible defaults. | P2 | GET /api/notes without params behaves as today; with params returns filtered/paged results; invalid params return 400 with ApiError; tests for normal, invalid, empty. |
| REQ-004 (DEFERRED) | Invalid path ids (non-numeric, zero, negative) and malformed JSON bodies return a consistent 400 ApiError; unknown id returns 404 ApiError. | P1 | Integration tests assert status and ApiError shape for each case. Current behavior is unverified; if already correct, only tests are added. |
| REQ-005 (DEFERRED) | Editing detects concurrent change (stale update) and warns instead of silently overwriting. | P3 | Update carrying a stale version/updatedAt gets 409; UI shows message. Depends on REQ-002. |

## 6. Non-Functional Requirements
| ID | Requirement | Measurement / Acceptance Criteria |
|---|---|---|
| REQ-006 (DEFERRED) | Accessibility of the UI: labelled controls, live-region feedback for search results and alerts, keyboard operability, visible focus. | Manual checklist plus browser test asserting roles/labels and keyboard flow for create, edit, delete, search. |
| REQ-007 (DEFERRED) | Dependency hygiene: remove the declared-but-unused gson dependency if confirmed unused. | Build and all tests pass without it. Requires explicit approval (pom.xml change). |
| REQ-008 (DEFERRED) | Continuous verification: a CI workflow runs mvn verify on push/PR with a documented way to handle Playwright browsers. | Workflow file present; run result recorded. Requires approval to add; no secrets used. |

## 7. Business Rules
- Title: non-blank, max 100 UTF-16 units; description: non-blank, max 1000; stored untrimmed (existing, retained).
- Data stays local; app listens on loopback only (existing, retained).
- BR-008 (Note has only id, title, description) is referenced in code and conflicts with REQ-002/005; needs an explicit decision.

## 8. Constraints
- Do not change Java release (26), Spring Boot version, or add/remove dependencies without human approval.
- Follow existing package layout (PackageStructureTest) and conventions; tests deterministic.
- No push/PR without Gate 3.

## 9. Dependencies
Existing stack only. REQ-005 depends on REQ-002. REQ-007 and REQ-008 depend on explicit approval.

## 10. Assumptions
- A-1: Single local user remains the target.
- A-2: Confluence content could not be read; no intent beyond the code is assumed.
- A-3: Existing tests pass currently (NOT verified in this stage).
- A-4: Search already exists client-side (index.html, app.js); REQ-001 only extends it.

## 11. Gate 1 Decision (user, 2026-12-14)
- APPROVED: REQ-002 (timestamps), REQ-003 (server-side search and paging). BR-008 is relaxed only to add createdAt and updatedAt.
- DEFERRED (not in this run): REQ-001, REQ-004, REQ-005, REQ-006, REQ-007, REQ-008. Consequences: pom.xml unchanged (gson stays), no CI workflow, no optimistic concurrency, no dedicated accessibility work.
- New constraint: both approved changes must be clearly visible in the UI.
- Open: expected note count (assumed small personal app); whether Playwright tests pass locally (verification will run them).

## 12. Approved Scope: Refined Acceptance Criteria

### REQ-002 Timestamps
- AC-002.1 Every note has createdAt and updatedAt (ISO-8601 UTC instants) in all API responses (create, get, list, update).
- AC-002.2 createdAt is set once at creation; update changes updatedAt (greater than or equal to the previous value) and never createdAt.
- AC-002.3 Existing databases (./data/notes-v2) start without data loss; existing notes get createdAt = updatedAt = migration time (true original time is unknown). Documented as a known limitation.
- AC-002.4 Clients cannot set the timestamps (request body fields ignored or rejected consistently with current unknown-field behavior).
- UI-002.1 Each note in the list visibly shows "Created: <local date/time>" and "Updated: <local date/time>", rendered in a time element with a machine-readable datetime attribute.
- UI-002.2 The details panel shows the same two values.
- UI-002.3 After editing a note, its Updated value visibly refreshes without a page reload.

### REQ-003 Server-side search and paging
- AC-003.1 GET /api/notes with no parameters returns the same JSON array of all notes as today (newest first), now with timestamps.
- AC-003.2 Optional parameters: q (case-insensitive substring match on title or description, max 100 chars, wildcards treated literally), limit (1 to 100), offset (0 or more). Results stay ordered newest first.
- AC-003.3 Response header X-Total-Count gives the total number of notes matching q, regardless of limit/offset.
- AC-003.4 Invalid parameters (non-numeric, limit out of range, negative offset, q too long) return 400 with the standard ApiError shape. An offset beyond the total returns 200 with an empty array.
- UI-003.1 A visible search box filters via the server; typing updates results (short debounce) and Escape or a Clear button resets.
- UI-003.2 A visible result count is always shown, e.g. "Showing 1-10 of 23 notes", "No notes match "abc"", in an aria-live region.
- UI-003.3 Visible paging controls: Previous, Next, "Page X of Y", and a page-size selector (5, 10, 25; default 10). Previous/Next are disabled at the ends. Controls are hidden or disabled when there is a single page.
- UI-003.4 Changing the search term returns to page 1. Creating a note shows page 1. Deleting the last note of a page moves to the previous page. Editing keeps the current page.
- UI-003.5 Stale responses never overwrite newer results (rapid typing).
- UI-003.6 Server errors during search/paging show the existing alert and keep the last good list.

### Unchanged constraints
Validation rules, loopback binding, Java 26, dependencies, package layout (web must not import persistence), no innerHTML/inline script/inline style (StaticUiGuardTest).
