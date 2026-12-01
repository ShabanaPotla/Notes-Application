
---
name: sdlc-workflow
description: Provides the reusable eight-stage SDLC workflow, stage transitions, artifact conventions, approval gates, and run recovery rules.
---

# SDLC Workflow Skill

## Purpose

Apply a consistent, traceable eight-stage SDLC process to every project run.

## Mandatory Reading

Before starting:
- Read root CLAUDE.md.
- Read .claude/rules/workflow.md.
- Read .claude/rules/security.md.
- Read the relevant run state.

## Workflow

1. Requirements Ingest
2. Requirements Analysis
3. Architecture
4. Design Review
5. Implementation Planning
6. Implementation
7. Code Review
8. Verification and Release

## Artifact Location

Store run-specific documents in:

docs/runs/<run-id>/

Use the established artifact names:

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

## Approval Gates

Gate 1:
Requirements must be explicitly approved by the user.

Gate 2:
Design-reviewed architecture and implementation plan must be explicitly approved by the user.

Gate 3:
The exact GitHub repository, branch, diff, test evidence and PR content must be shown to the user. Obtain explicit authorization before pushing or creating a PR.

## Stage Rules

- Never skip a stage.
- Never fabricate an artifact.
- Never mark a stage approved without human approval where required.
- Never implement unapproved tasks.
- Never publish external changes without authorization.
- Mark downstream artifacts stale when upstream inputs change.

## Handoff

Every stage must provide:
- Run ID
- Stage
- Status
- Inputs
- Outputs
- Findings
- Unresolved questions
- Next agent

## Recovery

Resume from the last valid stage.

Do not repeat completed work unless:
- The user requests a rerun.
- An upstream artifact changed.
- A required artifact is invalid or missing.

Preserve previous run artifacts.
