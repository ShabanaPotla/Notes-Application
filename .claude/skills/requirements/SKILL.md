
---
name: requirements
description: Helps retrieve, clarify, structure, validate, and trace requirements from approved source documents and Confluence or Jira.
---

# Requirements Skill

## Purpose

Create reliable, testable and traceable requirements.

## Source Rules

Use only sources authorized by the user.

Supported sources:
- Confluence
- Jira
- Word documents
- User-provided requirements
- Existing project documentation

For Confluence and Jira:
- Use actual available MCP or connector tools.
- Verify the selected workspace and source.
- Record source identifiers and URLs.
- Prefer read-only access.
- Never assume that a connection points to the intended workspace.

## Requirement Categories

Separate requirements into:

1. Functional requirements
2. Non-functional requirements
3. Business rules
4. Constraints
5. Dependencies
6. Out-of-scope items

## Requirement IDs

Use stable identifiers:

REQ-001
REQ-002
REQ-003

Do not reuse identifiers.

## Acceptance Criteria

Every requirement should have testable acceptance criteria.

Prefer Given/When/Then where useful.

Example:

Given a valid request
When the user submits the request
Then the system returns the expected result.

## Clarification

Ask the user about:
- Missing business rules
- Conflicting statements
- Unclear expected behavior
- Missing validation rules
- Unspecified error scenarios

Do not invent answers.

## Traceability

Every requirement should be traceable to:
- Its original source
- Architecture components
- Implementation tasks
- Code changes where practical
- Verification evidence

## Output

Use the run-specific requirements document.

Do not mark requirements approved without explicit user approval.
