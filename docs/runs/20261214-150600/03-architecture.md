---
run_id: "20261214-150600"
stage: architecture
agent: architect
status: draft - design-reviewed (see 04-design-review.md)
inputs: [01-requirements.md]
created: "2026-12-14"
---

# Architecture: timestamps (REQ-002) and server-side search/paging (REQ-003)

Existing layering is kept: web -> service -> persistence. No new dependencies, no pom.xml change.

## Components and responsibilities
| Component | Change | Traces to |
|---|---|---|
| schema.sql | Add created_at, updated_at columns via idempotent ALTER ... ADD COLUMN IF NOT EXISTS with default CURRENT_TIMESTAMP (also in CREATE TABLE for fresh DBs). | REQ-002, AC-002.3 |
| model.Note | Record becomes (id, title, description, createdAt, updatedAt) with java.time.Instant. | AC-002.1 |
| persistence.NoteRepository / JdbcNoteRepository | Explicit RowMapper (reads TIMESTAMP WITH TIME ZONE as OffsetDateTime, converts to Instant). update sets updated_at = CURRENT_TIMESTAMP and never touches created_at. New search(q, limit, offset) and count(q); findAll remains. LIKE on LOWER(title)/LOWER(description) with escaped %, _ and the escape char, ESCAPE clause, parameterised only, ORDER BY id DESC. | AC-002.2, AC-003.2 |
| service.NoteService + new service.NotePage(items, total) | list(q, limit, offset) returns NotePage; update re-reads the row so returned timestamps are authoritative. Normalises q (trim, null if blank). | AC-003.x |
| web.NoteController | GET /api/notes accepts optional q, limit, offset (bean validation: limit 1..100, offset >= 0, q size <= 100; method validation enabled). Returns array body plus X-Total-Count header. No params: all notes, same body shape as today. | AC-003.1 to AC-003.4 |
| GlobalExceptionHandler | Existing mappings already turn validation and type-mismatch failures into 400 ApiError; verified by new tests, changed only if a test shows a gap. | AC-003.4 |
| static/index.html, style.css | Search box with Clear, result count live region, pager (Previous, page label, Next), page-size select, timestamp elements in note items and details. No inline script/style. | UI-002.x, UI-003.x |
| static/app.js | State: query, page, pageSize, total. All list loads call GET /api/notes?q&limit&offset and read X-Total-Count. Debounced search, request-sequence guard against stale responses, page adjustment after delete/create, timestamps rendered with textContent and Intl.DateTimeFormat in the user locale. Client-side filter removed (server is the single source of truth). | UI-002, UI-003 |

## Data flow
1. UI calls GET /api/notes?q=..&limit=10&offset=0.
2. Controller validates params, calls service.list.
3. Service calls repository.search and count (read-only transaction).
4. Controller returns 200, JSON array, X-Total-Count.
5. UI renders items, timestamps, count text and pager state; if the offset exceeds the total it clamps the page and refetches once.
Create/update/delete keep their endpoints; responses now include timestamps. After a write the UI reloads the current (or adjusted) page.

## API contract (additions)
- Note JSON: {id, title, description, createdAt, updatedAt} (ISO-8601 UTC).
- GET /api/notes?q=&limit=&offset= ; header X-Total-Count: total matches.
- Errors: existing ApiError shape, 400 for invalid params.

## Technology decisions
- D-1 Total count via header, not a JSON envelope: keeps the body backward-compatible (AC-003.1) and avoids breaking existing tests/clients.
- D-2 Plain SQL LIKE with LOWER and escaping: no new dependency; fine for a small personal dataset. Not full-text search.
- D-3 TIMESTAMP WITH TIME ZONE and Instant: unambiguous UTC; the browser localises for display.
- D-4 Offset paging (not keyset): simple, adequate for small data; ordering by id DESC is stable.
- D-5 Migration is idempotent SQL in schema.sql (already run at every start by spring.sql.init.mode=always); no Flyway/Liquibase.
- D-6 Backfill of existing rows uses migration time; original times are unrecoverable.

## Security
Parameterised SQL only; wildcard escaping; q length cap and limit cap bound work per request; all UI text via textContent; Host/Origin filter and CSP unaffected; clients cannot write timestamps.

## Testing approach (deterministic)
Repository tests on in-memory H2; service tests with FakeNoteRepository; controller tests; API integration tests; Playwright UI tests. Tests never assert exact current time, only relations (createdAt <= updatedAt, update does not change createdAt) and presence/format.

## Deferred
REQ-001, 004, 005, 006, 007, 008.
