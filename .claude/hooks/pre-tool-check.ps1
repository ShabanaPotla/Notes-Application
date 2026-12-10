
$ErrorActionPreference = "Stop"

# Fail closed: any unexpected terminating error blocks the command.
trap {
    [Console]::Error.WriteLine("Unexpected hook error. Blocking the command for safety.")
    exit 2
}

try {
    $rawInput = [Console]::In.ReadToEnd()
    $hookInput = $rawInput | ConvertFrom-Json
    $command = [string]$hookInput.tool_input.command
}
catch {
    [Console]::Error.WriteLine("Could not parse hook input. Blocking the command for safety.")
    exit 2
}

if ([string]::IsNullOrWhiteSpace($command)) {
    exit 0
}

$blockedPatterns = @(
    'git\s+reset\s+--hard',
    'git\s+clean\s+-fd',
    'Remove-Item\s+.*-Recurse',
    'rmdir\s+/s',
    'del\s+/f\s+/s'
)

foreach ($pattern in $blockedPatterns) {
    if ($command -match $pattern) {
        [Console]::Error.WriteLine(
            "Blocked potentially destructive command. Review it manually: $command"
        )
        exit 2
    }
}

Write-Output "Basic safety check passed."
exit 0
