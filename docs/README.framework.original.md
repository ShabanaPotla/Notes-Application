
# AI-Powered SDLC Automation Framework

A reusable Agentic Software Development Life Cycle framework built using Claude through CodeMie.

## Overview

This framework coordinates specialist AI agents to automate the software development lifecycle while keeping humans in control of important decisions.

## Technology

- Claude through CodeMie
- Claude Code-compatible agent configuration
- Atlassian MCP for authorized Confluence/Jira retrieval
- Git and GitHub for version control and pull requests
- Java and Maven for Java-based target projects

The framework does not require every target project to use the same application stack.

## SDLC Stages

1. Requirements Ingest
2. Requirements Analysis
3. Architecture
4. Design Review
5. Implementation Planning
6. Implementation
7. Code Review
8. Verification and Release

## Agent Architecture

One Orchestrator coordinates eight specialist agents.

See `.claude/agents/` for agent instructions.

## Project Structure

```text
.claude/
  agents/
  commands/
  hooks/
  rules/
  skills/
  settings.json

docs/
  templates/
  runs/

src/
  main/
  test/
```

## Approval Gates

### Gate 1
Human approval of requirements.

### Gate 2
Human approval of design-reviewed architecture and implementation plan.

### Gate 3
Human authorization for the exact GitHub push and pull request.

## Starting a Run

From the repository root, launch the Claude CLI using your configured CodeMie command.

Then use:

`/start-sdlc`

## Other Commands

- `/resume-sdlc`
- `/status-sdlc`
- `/review-sdlc`

## Run Artifacts

Every run is stored separately in:

`docs/runs/<run-id>/`

Previous runs must not be overwritten.

## Security

- Never commit credentials.
- Keep `.mcp.json` local.
- Use `.mcp.json.example` as the shareable configuration example.
- Keep Confluence access read-only unless explicitly authorized.
- Require human approval before external GitHub writes.
- Do not transfer confidential employer information to personal services.

## Current Limitations

The framework must be validated against the installed CodeMie and Claude CLI versions.

Agent delegation, custom commands, MCP integration and hooks must be tested in the actual environment before being treated as operational.

No successful pipeline execution should be claimed until the end-to-end test has passed.
