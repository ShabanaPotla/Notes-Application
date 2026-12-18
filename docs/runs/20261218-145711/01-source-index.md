---
run_id: "20261218-145711"
stage: requirements-ingest
agent: requirements-ingest
status: completed
created: "2026-12-18"
---

# Source Index

## Sources read (read-only; nothing edited or commented)
| # | Source | Location | Notes |
|---|---|---|---|
| S1 | Jira issue KAN-12 (Task, High, To Do) | potlashabana.atlassian.net, cloudId 6a398bb1-1820-4492-986c-56f1be375406 | Primary requirement. Labels: notes-app, reliability, REQ-004. 0 comments. |
| S2 | requirements.md (repo root), REQ-004 row and sections 7-12 | repo | Original deferred REQ-004 wording and project constraints. |
| S3 | GlobalExceptionHandler.java, ApiError.java, NoteController.java (read only) | src/main/java/org/example/notes/web | Used only to describe current behavior. |
| S4 | NotesApiIntegrationTest.java (read only) | src/test/java/org/example/notes | Existing error-path tests. |

No Confluence pages were read. No other Jira issues were read. No crawling.

## KAN-12 content (verbatim essentials)
Epic A: Reliability and quality hardening | P1 | Estimate S | Source: deferred REQ-004.
Story: As a user, I want invalid ids and bad request bodies to return a consistent error so that the UI and API clients behave predictably.

Acceptance criteria:
1. Non-numeric, zero or negative id on GET, PUT or DELETE /api/notes/{id} -> 400 with an ApiError body.
2. Unknown id on GET, PUT or DELETE -> 404 with an ApiError body.
3. Malformed JSON in create or update -> 400 with an ApiError body.
4. If current behavior already satisfies these rules, only integration tests are added.

Notes: keep Java, dependencies, package layout and loopback-only binding unchanged. Tests must be deterministic.

## Observed current behavior (code/test inspection only; no tests were run)
- GlobalExceptionHandler maps all errors to ApiError(status, error, message, fieldErrors).
- Malformed JSON -> 400 "Request body is missing or not valid JSON" (existing test asserts 400 for "{bad" on POST).
- Non-numeric and overflowing ids -> 400 (existing test, GET only).
- Unknown id -> 404 ApiError (existing test covers GET, PUT, DELETE).
- ZERO and NEGATIVE ids currently return 404, asserted by existing test nonNumericAndHugeIdsReturn400AndZeroOrNegativeReturn404. This CONFLICTS with KAN-12 AC1.
- Non-numeric id on PUT and DELETE, and malformed JSON on PUT, have no explicit test found.
