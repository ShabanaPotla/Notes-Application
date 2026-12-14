---
run_id: "20261214-150600"
stage: design-review
agent: design-reviewer
status: passed with conditions (iteration 1 of max 3)
inputs: [01-requirements.md, 03-architecture.md]
iterations: 1
created: "2026-12-14"
---

# Design Review

Reviewed against the approved requirements and the existing code. Architecture and review were produced in the same orchestrated session; the human review at Gate 2 is the independent check.

## Findings
| ID | Severity | Finding | Resolution |
|---|---|---|---|
| DR-01 | Blocking (resolved) | Existing ./data/notes-v2 files lack the new columns; CREATE TABLE IF NOT EXISTS would not add them and the app would fail. | Idempotent ALTER TABLE ... ADD COLUMN IF NOT EXISTS in schema.sql; repository test starts from the old table shape. Backfill = migration time (D-6). |
| DR-02 | Blocking (resolved) | JdbcClient query(Note.class) may not map H2 TIMESTAMP WITH TIME ZONE to Instant. | Explicit RowMapper via OffsetDateTime; covered by repository tests. |
| DR-03 | High (resolved) | A JSON envelope for paging would break the current array contract and tests. | Header X-Total-Count (D-1). |
| DR-04 | High (resolved) | Existing Playwright tests may assume all notes are visible; with paging and a shared DB, seeded notes can fall onto page 2. | Tests locate notes by unique title via search or page 1 (newest first); update existing ENH-002 tests for debounce and server search (TASK-009). |
| DR-05 | Medium (resolved) | Stale responses when typing quickly. | Request sequence counter in app.js and debounce (UI-003.5). |
| DR-06 | Medium (resolved) | LIKE wildcards in user input would act as patterns. | Escape %, _ and the escape char with an ESCAPE clause; test with such characters. |
| DR-07 | Medium (resolved) | update returning a rebuilt Note would carry wrong timestamps. | Service re-reads after update. |
| DR-08 | Medium (resolved) | Time-based assertions and locale/timezone make tests flaky. | Assert relations and format only. |
| DR-09 | Medium (resolved) | Empty page after deleting the last item of a page, or offset beyond total. | UI moves back one page; API returns 200 with empty array and total (AC-003.4). |
| DR-10 | Low | PackageStructureTest and StaticUiGuardTest restrict imports and markup (no innerHTML, inline style/script). | Design complies; relevant tests listed in plan. |
| DR-11 | Low | README, CHANGELOG and javadoc still state BR-008 and the earlier removal of timestamps. | TASK-010. |
| DR-12 | Info | Deferred REQ-001 overlaps slightly: the count line shows "No notes match ..." which gives basic no-result feedback. | Noted; REQ-001 stays deferred. |

## Risks
- Note volume unknown; offset paging and LIKE are fine for small data.
- Playwright pass status unknown locally; UI evidence depends on it.

## Verdict
No unresolved blocking findings. Proceed to Gate 2.
