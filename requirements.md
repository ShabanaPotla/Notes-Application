---
run_id: "20261218-145711"
stage: requirements-analysis
agent: requirements-analyst
status: approved (Gate 1)
inputs: [01-source-index.md]
iteration: 1
created: "2026-12-18"
---

# Requirements: KAN-12 Consistent error responses (original REQ-004)

## 1. Overview
Make error handling for /api/notes/{id} and note create/update bodies consistent and verified. Per KAN-12 AC4, if current behavior already complies, only integration tests are added. Current behavior (unverified by execution) complies except for zero/negative ids, which return 404 instead of 400.

## 2. Out of Scope
Java/Spring/dependency changes, package layout, loopback binding, UI redesign, new endpoints, Jira/Confluence edits, any push/PR without Gate 3.

## 3. Functional Requirements
| ID | Requirement | Priority | Acceptance Criteria |
|---|---|---|---|
| REQ-004.1 | A non-numeric id (including values overflowing long) on GET, PUT, DELETE /api/notes/{id} returns 400 with an ApiError body. | P1 | Integration tests for each of the 3 methods assert 400, JSON content type, ApiError fields (status=400, error, message, fieldErrors). |
| REQ-004.2 | A zero or negative id on GET, PUT, DELETE /api/notes/{id} returns 400 with an ApiError body. | P1 | Integration tests for ids 0 and -3 on each method assert 400 + ApiError. Requires changing current 404 behavior and the existing test (see Q1). |
| REQ-004.3 | A well-formed positive id that does not exist returns 404 with an ApiError body on GET, PUT, DELETE. | P1 | Tests assert 404 + ApiError for each method (largely existing). |
| REQ-004.4 | Malformed JSON in POST /api/notes and PUT /api/notes/{id} returns 400 with an ApiError body, and nothing is stored/changed. | P1 | Tests for truncated JSON, non-JSON text, wrong field type, empty body, on both POST and PUT; note unchanged after failed PUT. |
| REQ-004.5 | Precedence is deterministic and documented: invalid id (400) is evaluated before body/not-found; for PUT with an invalid body and a missing id the existing rule (body 400 before 404) is retained. | P2 | Test(s) assert the chosen precedence (see Q2). |
| REQ-004.6 | If a case already conforms, only tests are added; production code changes are limited to what a failing case requires. | P1 | Each case recorded in verification as already-passing or fixed. |

## 4. Non-Functional Requirements
| ID | Requirement | Acceptance Criteria |
|---|---|---|
| REQ-004.NF1 | Error bodies never leak stack traces, SQL or internals; details are logged only. | Tests assert message is generic; no 500 for any listed case. |
| REQ-004.NF2 | Tests are deterministic, with no external dependencies, using the existing test framework and DB cleanup. | Repeat runs give identical results. |
| REQ-004.NF3 | No change to Java release, dependencies, package layout (PackageStructureTest) or loopback-only binding. | pom.xml and structure tests unchanged/passing when run. |
| REQ-004.NF4 | No regression of existing behavior (validation 400 with field names, REQ-002/003 behavior). | Full existing suite runs green in verification (to be executed, not assumed). |

## 5. Business Rules / Constraints
Existing validation rules (title max 100, description max 1000, non-blank) unchanged. Existing 415->400 deviation (AD-05) retained.

## 6. Assumptions
- A-1: ApiError shape stays exactly as is (status, error, message, fieldErrors).
- A-2: UI needs no change (error alert already renders ApiError message); to be confirmed in architecture.
- A-3: Current-behavior findings come from reading code/tests only; not executed in this stage.
- A-4: Single local user; unknown routes (/api/unknown) remain 404 ApiError.

## 7. Open Questions (needed for Gate 1)
- Q1 (blocking): KAN-12 says zero/negative ids -> 400, but the existing approved test asserts 404 for them. Confirm: change to 400 as KAN-12 states (REQ-004.2) and update that test? Recommended: yes.
- Q2: For PUT with invalid body AND invalid id (e.g. /api/notes/0 with bad JSON), which wins? Recommended: id error 400 first (either way status is 400).
- Q3: Should POST/PUT with wrong Content-Type (currently 400, not 415) stay as is? Recommended: yes, out of scope.
- Q4: Is the UI expected to show anything special for these errors, or are API-level tests sufficient? Recommended: API only.

## 8. Traceability
KAN-12 AC1 -> REQ-004.1, .2 | AC2 -> REQ-004.3 | AC3 -> REQ-004.4 | AC4 -> REQ-004.6 | Notes -> NF2, NF3.
