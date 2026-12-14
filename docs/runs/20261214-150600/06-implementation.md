---
run_id: "20261214-150600"
stage: implementation
agent: developer
status: complete (TASK-001 to TASK-010); TASK-011 is the verification stage
inputs: [05-plan.md]
created: "2026-12-14"
---

# Implementation Record

Branch: feature/notes-timestamps-search-paging (off development). pom.xml unchanged; no dependencies added.

| Task | Result | Files |
|---|---|---|
| TASK-001 | Done. created_at/updated_at in CREATE TABLE plus idempotent ALTER ... ADD COLUMN IF NOT EXISTS. | src/main/resources/schema.sql |
| TASK-002 | Done. Note has createdAt/updatedAt (Instant); explicit RowMapper via OffsetDateTime; insert re-reads the row; update sets updated_at. | model/Note, persistence/JdbcNoteRepository, NoteRepository |
| TASK-003 | Done. search(q,limit,offset) and count(q); LIKE on LOWER() with ESCAPE; user percent, underscore and the escape character are literal. The escape character is an exclamation mark (a backslash was avoided for tooling reasons; behaviour is identical). | persistence/* |
| TASK-004 | Done. NotePage; NoteService.list(q,limit,offset) (read-only transaction); update re-reads the row. The old list() was replaced. | service/NotePage, NoteService |
| TASK-005 | Done. q (max 100), limit (1-100), offset (>=0) validated; X-Total-Count header; the existing GlobalExceptionHandler already maps these failures to 400 ApiError, so it was not changed. | web/NoteController |
| TASK-006 | Done. New and updated backend tests (repository incl. migration from an old table, service, controller, API integration). | src/test |
| TASK-007 | Done. Search box + Clear, live result count, pager, page-size select, Created/Updated lines. | index.html, style.css |
| TASK-008 | Done. Server-side search with 250 ms debounce, stale-response guard, paging, count text, timestamps, page adjustment. | app.js |
| TASK-009 | Done. New Playwright class (9 scenarios x 4 browsers); existing browser test route globs updated because the list URL now has a query string; StaticUiGuardTest extended. | src/test browser, StaticUiGuardTest |
| TASK-010 | Done. README, CHANGELOG, root docs. | README.md, CHANGELOG.md |

## Deviations and notes
- Existing tests that built Note with three arguments now use a test helper TestNotes.note(...) with a fixed timestamp (deterministic).
- Two tests that asserted exactly id/title/description (API response and column list) were updated to include the timestamps, as approved (BR-008 relaxed for timestamps only).
- Existing ENH-002 browser tests were kept; they now exercise server-side search (their names still say client-side).
- NoteRepository.findAll() remains (used by test cleanup); main code no longer uses it.
