
# AI-Powered SDLC Automation Framework

## Project Mission

Build a reusable Agentic SDLC Automation Framework using Claude through CodeMie.

The framework retrieves selected user stories and supporting requirements from personal Confluence, processes them through the complete Software Development Life Cycle, implements approved changes, verifies the implementation, and prepares a Pull Request in personal GitHub.

The framework must operate with human approval at important stages.

## Technology and Integrations

- AI Assistant: Claude
- AI Environment: CodeMie
- Requirements Source: Personal Confluence
- Confluence Integration: Atlassian MCP
- Delivery Platform: Personal GitHub
- Programming Language: Java
- Build Tool: Maven
- Automation Components: Agents, Skills, Rules, Prompts and Hooks

## Fixed SDLC Workflow

1. Requirements
2. Architecture
3. Design Review
4. Implementation Planning
5. Implementation
6. Code Review
7. Verification
8. Pull Request Creation

Never change this workflow without explicit human approval.

## Agent Architecture

The framework consists of one orchestrator and eight specialist agents.

1. orchestrator
2. requirements-ingest
3. requirements-analyst
4. architect
5. design-reviewer
6. implementation-planner
7. developer
8. code-reviewer
9. verifier-release

The orchestrator coordinates all specialist agents.

Agents communicate through structured artifact files.

## Human Approval Gates

### Gate 1: Requirements Approval

The user must review and approve requirements.md before architecture begins.

### Gate 2: Design and Planning Approval

The user must approve the design-reviewed architecture and implementation plan before implementation begins.

### Gate 3: GitHub Delivery Approval

Before pushing changes or creating a PR, Claude must show:

- GitHub account
- Repository
- Branch
- Files changed
- Git diff
- Verification results
- Changelog
- Complete PR description

The user must explicitly authorize the external action.

## Required Root Documents

- requirements.md
- architecture.md
- design-review.md
- impl-plan.md
- CHANGELOG.md

## Run Artifacts

Each execution must use a unique run directory:

docs/runs/<run-id>/

Each run should contain:

- 01-source-index.md
- 01-requirements.md
- 02-analysis.md
- 03-architecture.md
- 04-design-review.md
- 05-plan.md
- 06-implementation.md
- 07-code-review.md
- 08-verification.md
- 09-pr-package.md
- state.json

## Traceability

Every requirement must have a stable ID:

REQ-001
REQ-002
REQ-003

Implementation tasks must use TASK IDs.

Design decisions, code changes and tests must be traceable to requirements.

## Security

- Never expose credentials or access tokens.
- Never commit .env files or .mcp.json.
- Never transfer confidential company information to personal accounts.
- Confluence access is read-only by default.
- Never push code or create a PR without explicit approval.
- Never execute destructive Git operations without explicit authorization.

## Java and Maven Rules

Inspect the existing pom.xml before modifying dependencies or Java versions.

Do not change the Java release, dependencies or project structure without human approval.

Use the existing project conventions.

Tests must be deterministic.

Never claim that a test passed unless it was actually executed.

## Completion Criteria

A workflow is complete when:

1. Requirements are approved.
2. Architecture is reviewed and approved.
3. Implementation plan is approved.
4. Approved implementation is completed.
5. Code review is completed.
6. Verification evidence is recorded.
7. PR package is prepared.
8. GitHub push and PR creation are completed only after explicit approval.
