# Implementation plan: ENH-003 Search notes by title and description

## Scope and approval
Only ENH-003 is in scope. All other proposed enhancements are explicitly rejected.

Goal: Add a search query parameter to the notes list endpoint so users can find notes by title and description, and add a search input in the UI. Matching should be case-insensitive substring match. Ordering remains newest-first.

Out of scope:
- Pagination
- Optimistic locking
- Idempotency key retention
- Maven run improvements
- Unsaved draft warning

## Jira mapping
- Epic: KAN-26 ENH-003 Search notes by title and description
- Story: KAN-27 ENH-003 Story: add search on notes list and UI
- Sub-tasks:
  - KAN-28 Backend: add q search parameter to GET /api/notes
  - KAN-29 Frontend: add search input and refresh notes list
  - KAN-30 Tests: add automated coverage for search scenarios

## Functional design
### API behavior
Endpoint: GET /api/notes

New optional query parameter:
- q: string

Rules:
- If q is absent, null, empty, or whitespace-only: return the same result as today (unfiltered list).
- If q is present and non-blank: return notes where title contains q OR description contains q, case-insensitive.
- Sorting: keep newest-first ordering (same as current behavior).
- Response schema: unchanged.

Implementation notes:
- Keep SQL parameterized.
- Use a case-insensitive approach compatible with H2, such as LOWER(title) LIKE LOWER(?) and LOWER(description) LIKE LOWER(?), with a value of '%' + q + '%'.

### UI behavior
- Add a search input near the notes list.
- When a query is entered, fetch the list using GET /api/notes?q=<url-encoded query>.
- When the search field is cleared, reload the unfiltered list.
- After create, update, or delete, reload the list using the current search query (if any).

## Implementation tasks
### TASK-001 (KAN-28): Backend search
Description:
- Parse q from the request query string.
- Treat blank or whitespace q as absent.
- Update repository query to filter by title/description case-insensitively.
- Ensure ordering remains newest-first.

Acceptance criteria:
- GET /api/notes?q=abc returns only notes whose title or description contains abc case-insensitively.
- GET /api/notes without q behaves exactly as today.
- GET /api/notes?q=   behaves like q absent.
- Results remain newest-first.
- SQL remains parameterized and does not concatenate q into SQL text.
- Response schema unchanged.

Complexity: Medium

Dependencies: none

### TASK-002 (KAN-30): Tests for search
Description:
- Add JUnit tests for:
  - title match
  - description match
  - case-insensitivity
  - no matches
  - q absent
  - q blank
  - ordering newest-first

Acceptance criteria:
- Tests cover title match, description match, case-insensitive match, no match.
- Tests cover q absent and q blank behavior.
- Test asserts ordering remains newest-first.

Complexity: Medium

Dependencies:
- TASK-001

### TASK-003 (KAN-29): UI search input
Description:
- Add a search input control.
- Update list loading to include q when present.
- Ensure URL encoding of q.
- Ensure list reload after create/edit/delete uses current query.

Acceptance criteria:
- Search input is visible and usable.
- Typing/submitting updates the list by calling the API with q.
- Clearing q reloads the full list.
- No-match shows the existing empty list message.
- Create/edit/delete still work and refresh the list respecting the active query.

Complexity: Low

Dependencies:
- TASK-001

## Implementation sequence
1. TASK-001 backend search
2. TASK-002 tests
3. TASK-003 UI

## Risks and mitigations
- Case-insensitive matching differences: use LOWER() based matching in H2 and confirm with tests.
- Performance for large datasets due to leading wildcard LIKE: acceptable for now; pagination is rejected and out of scope.
- Query encoding issues in the browser: always URL-encode q.
