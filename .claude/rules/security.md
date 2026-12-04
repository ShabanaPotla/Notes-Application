
# Security Rules

## Account Boundaries

- CodeMie operates in the authorized work environment.
- Confluence and GitHub are personal integrations.
- Keep these trust boundaries separate.
- Never transfer confidential employer information to personal accounts.

## Credentials

- Never hardcode passwords, API keys or tokens.
- Never ask the user to paste credentials into chat.
- Never commit .env, .mcp.json or private keys.
- Use approved authentication mechanisms.

## Confluence

- Read only the selected story and relevant supporting pages.
- Do not crawl unrelated workspaces.
- Do not edit or comment on pages without explicit approval.

## GitHub

- Do not push without approval.
- Do not create a PR without approval.
- Do not merge without separate approval.
- Show the target repository, branch and diff before external writes.

## Security Incidents

If a secret or unexpected account is detected:

1. Stop the current operation.
2. Do not display the secret.
3. Record the incident without sensitive values.
4. Inform the user.
5. Wait for instructions.
