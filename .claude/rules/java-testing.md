
# Java and Testing Rules

## Java

- Inspect the existing Java version.
- Inspect pom.xml before changing dependencies.
- Follow existing package conventions.
- Use clear class and method names.
- Follow SOLID principles where appropriate.
- Validate external input.
- Handle errors explicitly.

## Maven

- Preserve the existing Maven configuration.
- Do not change Java versions without approval.
- Do not add dependencies without approval.
- Use existing Maven plugins where possible.

## Testing

- Follow the configured testing framework.
- Write tests for normal behaviour.
- Test invalid input.
- Test missing fields.
- Test Not Found scenarios.
- Test error handling.
- Avoid external production dependencies in unit tests.

## Verification

Record:

- Test command
- Exit code
- Test results
- Failed tests
- Skipped checks

Never fabricate test results.
