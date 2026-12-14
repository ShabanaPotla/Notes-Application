---
run_id: "20261214-150600"
stage: requirements-analysis
agent: requirements-analyst
status: draft
inputs: [01-source-index.md]
created: "2026-12-14"
---

# Analysis: gaps and proposed enhancements

Method: static reading of main sources, pom.xml, config, schema, UI. Nothing was built or run.

## Strengths
Layered structure, parameterised SQL, declarative validation mirrored by DB constraints, loopback binding with Host/Origin checks and CSP, broad test suite including persistence restart and browser tests.

## Gaps
| # | Gap | Evidence | Severity | Maps to |
|---|---|---|---|---|
| G1 | No distinct "no results" feedback for search | index.html has only the empty-state paragraph "No notes yet..." | Low | REQ-001 |
| G2 | No created/updated metadata | Note record and schema.sql have only id/title/description | Medium | REQ-002 |
| G3 | List returns every note; search is client-side only | NoteService.list, findAll has no limit | Medium (scales poorly) | REQ-003 |
| G4 | Error handling for bad ids/bodies not confirmed | GlobalExceptionHandler not reviewed in depth; tests not run | Medium | REQ-004 |
| G5 | Lost-update risk on edit | update is last-write-wins | Low (single user) | REQ-005 |
| G6 | Accessibility not evidenced | search/alert have labels and role=alert, but no live region for result counts; focus handling unverified | Low-Medium | REQ-006 |
| G7 | Unused dependency | pom.xml comment: gson unused, removal candidate | Low | REQ-007 |
| G8 | No CI | No workflow files tracked | Medium | REQ-008 |
| G9 | Ordering fixed to id DESC; no sort options | JdbcNoteRepository.findAll | Low | not proposed |

## Proposed enhancements (priority order)
1. REQ-004 (P1) harden/test error handling.
2. REQ-001 (P1) no-results feedback.
3. REQ-002, REQ-003 (P2) timestamps, server-side search/paging.
4. REQ-006, REQ-007, REQ-008 non-functional.
5. REQ-005 (P3) optimistic concurrency, optional.

## Open questions
1. Confluence space was not readable here. Is there a requirements page to read, and can Atlassian access be provided or the text pasted?
2. May BR-008 (fields limited to id/title/description) be relaxed for timestamps (REQ-002)?
3. Which enhancements are in scope for this run? Suggested minimal set: REQ-001, REQ-004, REQ-006.
4. Approve removing gson (pom.xml change) and adding a CI workflow?
5. Expected maximum number of notes (drives need for REQ-003)?
6. Do the existing tests, including Playwright, pass on your machine? Verification stage will run them.

## Risks
Schema change (REQ-002) needs a safe migration for existing ./data/notes-v2 files; Playwright in CI needs browser installation; Java 26 availability on CI runners.
