
---
description: Resume an interrupted or previously started SDLC run.
---

# Resume SDLC

Resume an existing SDLC run safely.

1. Read CLAUDE.md and applicable rules.
2. Inspect docs/runs/ for existing runs.
3. Identify the requested run ID.
4. Read its state.json.
5. Validate the latest stage artifact.
6. Check approval status.
7. Identify stale downstream artifacts.
8. Report the last completed stage and next action.
9. Ask the user before rerunning a completed stage if necessary.
10. Continue using the orchestrator.

Do not assume an earlier approval applies to changed requirements, architecture or implementation plans.

Never repeat completed work unnecessarily.
