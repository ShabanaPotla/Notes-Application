
---
name: code-quality
description: Provides a reusable code-quality, security, testing, dependency and review checklist for implementation and independent code review.
---

# Code Quality Skill

## Purpose

Maintain consistent code quality across projects.

## Correctness

- Verify implementation against approved requirements.
- Check acceptance criteria.
- Identify incorrect logic.
- Check boundary conditions.

## Security

- Do not hardcode credentials.
- Validate external input.
- Avoid exposing sensitive information.
- Review authorization and access control where applicable.
- Check unsafe file and network operations.

## Error Handling

Review:
- Missing resources
- Invalid input
- Empty data
- API failures
- Unexpected exceptions
- Timeout scenarios

## Testing

Check:
- Happy path
- Negative path
- Not Found
- Missing fields
- Invalid values
- Boundary conditions
- Integration behavior

## Code Clarity

- Use meaningful names.
- Keep methods focused.
- Avoid unnecessary complexity.
- Follow existing conventions.

## DRY

- Identify duplicated logic.
- Recommend reusable methods where appropriate.
- Avoid unnecessary abstraction.

## Dependency Safety

- Inspect dependency versions.
- Check compatibility.
- Identify unnecessary dependencies.
- Use available vulnerability-checking tools when configured.
- Do not claim a vulnerability without evidence.

## Review Findings

Every finding should include:
- ID
- Severity
- File and location
- Description
- Impact
- Recommended fix

## Evidence

Never report a test as passed unless it was actually executed and passed.
