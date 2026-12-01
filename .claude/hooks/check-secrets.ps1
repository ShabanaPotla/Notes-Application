
$ErrorActionPreference = "Stop"

# Fail closed: any unexpected terminating error blocks the command.
trap {
    [Console]::Error.WriteLine("Unexpected hook error. Blocking the command for safety.")
    exit 2
}

try {
    $rawInput = [Console]::In.ReadToEnd()
    $hookInput = $rawInput | ConvertFrom-Json
}
catch {
    [Console]::Error.WriteLine("Could not parse hook input.")
    exit 2
}

$command = [string]$hookInput.tool_input.command

# Scan staged files when a Git commit is being attempted.
if ($command -notmatch 'git\s+commit') {
    exit 0
}

$stagedFiles = git diff --cached --name-only --diff-filter=ACMR

if (-not $stagedFiles) {
    Write-Output "No staged files to inspect."
    exit 0
}

$patterns = @(
    '-----BEGIN ((RSA|EC|OPENSSH|DSA|ENCRYPTED) )?PRIVATE KEY-----',
    '(?i)password\s*=\s*["''][^"'']+',
    '(?i)api[_-]?key\s*=\s*["''][^"'']+',
    '(?i)client[_-]?secret\s*=\s*["''][^"'']+',
    '(?i)access[_-]?token\s*=\s*["''][^"'']+'
)

$found = $false

foreach ($file in $stagedFiles) {
    if (Test-Path -LiteralPath $file -PathType Leaf) {
        $content = Get-Content -LiteralPath $file -Raw

        foreach ($pattern in $patterns) {
            if ($content -match $pattern) {
                [Console]::Error.WriteLine(
                    "Possible secret detected in staged file: $file"
                )
                $found = $true
            }
        }
    }
}

if ($found) {
    [Console]::Error.WriteLine(
        "Commit blocked. Inspect the staged files and remove sensitive information."
    )
    exit 2
}

Write-Output "Basic staged-file secret check passed."
exit 0
