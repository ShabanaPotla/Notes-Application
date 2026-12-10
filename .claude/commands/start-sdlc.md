
---
description: Start a new Agentic SDLC pipeline run.
---

# Start SDLC

Start a new Agentic SDLC pipeline run.

1. Read CLAUDE.md and all applicable rules.
2. Ask the user for the requirement source if it has not been provided.
3. Create a unique run ID using the current date and time.
4. Create docs/runs/<run-id>/.
5. Initialize state.json using the run-state template.
6. Invoke the orchestrator agent.
7. Start with Requirements Ingest.
8. Do not proceed beyond Gate 1 without explicit user approval.

Before starting, check whether the user wants a new run or to resume an existing run.

Never overwrite previous run artifacts.
