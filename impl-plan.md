---
run_id: "20261214-150600"
stage: implementation-planning
agent: implementation-planner
status: draft - awaiting Gate 2
inputs: [01-requirements.md, 03-architecture.md, 04-design-review.md]
created: "2026-12-14"
---

# Implementation Plan

No pom.xml changes. No commits or pushes until Gate 3.

| Task | Description | Depends on | Traces to | Files |
|---|---|---|---|---|
| TASK-001 | Schema: add created_at/updated_at (CREATE and idempotent ALTER). | - | REQ-002, DR-01 | schema.sql |
| TASK-002 | Note record with createdAt/updatedAt; JdbcNoteRepository RowMapper; update sets updated_at; refresh BR-008 javadoc. | 001 | REQ-002, DR-02 | model/Note, persistence/* |
| TASK-003 | Repository search(q,limit,offset) and count(q) with escaped LIKE. | 002 | REQ-003, DR-06 | NoteRepository, JdbcNoteRepository |
| TASK-004 | Service: NotePage, list(q,limit,offset), update re-reads row, q normalisation. | 003 | REQ-002/003, DR-07 | service/* |
| TASK-005 | Controller: q/limit/offset validation, X-Total-Count header; confirm ApiError mapping for bad params. | 004 | REQ-003 | web/NoteController (handler only if needed) |
| TASK-006 | Backend tests: JdbcNoteRepositoryTest (incl. migration from old table shape), FakeNoteRepository, NoteServiceTest, NoteControllerTest, NotesApiIntegrationTest, PersistenceRestartTest/PerformanceTest adjustments. Cases: normal, invalid params, missing fields, not found, wildcards, offset beyond total. | 005 | REQ-002/003 | src/test |
| TASK-007 | UI markup/CSS: timestamps in items and details, search + Clear, count live region, pager, page-size select. | 005 | UI-002.x, UI-003.x | index.html, style.css |
| TASK-008 | app.js: server-side search with debounce and stale guard, paging, count text, timestamp rendering, page adjustment after create/delete. | 007 | UI-002, UI-003 | app.js |
| TASK-009 | UI tests: update existing ENH-002 browser tests; add Playwright scenarios for timestamps, count, paging, page size, search reset, edit refreshes Updated; extend StaticUiGuardTest for new element ids. | 008 | UI ACs, DR-04, DR-08 | src/test browser, StaticUiGuardTest |
| TASK-010 | Docs: README (API and UI), CHANGELOG, root docs. | 008 | DR-11 | README.md, CHANGELOG.md |
| TASK-011 | Verification stage: run mvn test (including Playwright), record real output and skipped checks. | 006, 009 | all | 08-verification.md |

## Order
001 -> 002 -> 003 -> 004 -> 005 -> (006 in parallel with 007 -> 008 -> 009) -> 010 -> 011.

## Blocked / unknowns
- TASK-009 and 011 depend on Playwright browsers working locally (unknown). If they do not, UI behavior is reported as not verified, never as passed.
- Expected note count unanswered; assumed small.

## Coverage
REQ-002: 001, 002, 004, 006, 007, 008, 009. REQ-003: 003, 004, 005, 006, 007, 008, 009.
