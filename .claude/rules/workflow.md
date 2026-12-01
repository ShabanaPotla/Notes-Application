
# Workflow Rules

## Fixed Workflow

Requirements
→ Architecture
→ Design Review
→ Implementation Planning
→ Implementation
→ Code Review
→ Verification
→ Pull Request

## Requirements

- Read the selected Confluence story.
- Identify functional and non-functional requirements.
- Ask questions about missing information.
- Assign REQ IDs.
- Wait for Gate 1 approval.

## Architecture

- Use approved requirements.
- Identify components and responsibilities.
- Document data flow and technology decisions.

## Design Review

- Review architecture independently.
- Identify risks and missing requirements.
- Record findings.
- Resolve blocking findings before planning approval.

## Implementation Planning

- Generate dependency-ordered tasks.
- Assign TASK IDs.
- Identify blocked tasks.
- Wait for Gate 2 approval.

## Implementation

- Implement only approved tasks.
- Add appropriate tests.
- Do not push code.

## Code Review

Review:

- Correctness
- Security
- Error handling
- Test coverage
- Code clarity
- DRY principle
- Dependency safety

## Verification

- Execute tests.
- Record actual test output.
- Identify failures.
- Check output documentation.

## Pull Request

Prepare:

- Summary
- Changes Made
- Test Evidence
- Known Limitations
- Reviewer Checklist

Wait for Gate 3 approval before pushing or creating the PR.

## Failure Handling

- Never hide failures.
- Retry transient failures once.
- Design review and code review allow a maximum of three iterations.
- Stop and escalate unresolved issues.
- Never invent successful results.
