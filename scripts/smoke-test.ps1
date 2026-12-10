<#
.SYNOPSIS
  Packaging and run smoke test for the Notes application (plan TASK-018).

.DESCRIPTION
  1. mvn clean package (tests are run separately) and checks the repackaged jar exists.
  2. Starts the jar on a free port with a temporary H2 file database and checks the API and the page.
  3. Stops only the process it started, starts again on the same database and checks the note survived.
  4. Starts the jar on an occupied port and checks that it fails with "already in use".
  5. Repeats the checks with "mvn spring-boot:run" on the same temporary database.
  Never touches ./data. Writes a log to target/smoke-test.log. Exit code 0 only when every check passed.

  Run from any directory:  powershell -File scripts/smoke-test.ps1
#>
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$Jar = Join-Path $RepoRoot 'target/NoteBook-1.0-SNAPSHOT.jar'
$WorkDir = Join-Path ([System.IO.Path]::GetTempPath()) ("notebook-smoke-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $WorkDir | Out-Null
$LogFile = Join-Path $WorkDir 'smoke-test.log'
$DbUrl = 'jdbc:h2:file:' + ((Join-Path $WorkDir 'smoke') -replace '\\', '/')

$script:Failures = New-Object System.Collections.Generic.List[string]
$script:Checks = 0
$script:Started = New-Object System.Collections.Generic.List[int]

function Log([string]$Message) {
    $line = '{0} {1}' -f (Get-Date -Format 'HH:mm:ss'), $Message
    Write-Host $line
    Add-Content -Path $LogFile -Value $line
}

function Check([string]$Name, [bool]$Condition, [string]$Detail = '') {
    $script:Checks++
    if ($Condition) {
        Log "PASS  $Name"
    } else {
        Log "FAIL  $Name $Detail"
        $script:Failures.Add($Name)
    }
}

function Get-FreePort {
    $listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, 0)
    $listener.Start()
    $port = ([System.Net.IPEndPoint]$listener.LocalEndpoint).Port
    $listener.Stop()
    return $port
}

# Returns @{ Status; Body; Headers }; a non-2xx status is returned, not thrown.
function Invoke-Http([string]$Method, [string]$Url, [string]$Body = $null) {
    $params = @{ Uri = $Url; Method = $Method; UseBasicParsing = $true; TimeoutSec = 15 }
    if (-not [string]::IsNullOrEmpty($Body)) {
        $params.Body = [System.Text.Encoding]::UTF8.GetBytes($Body)
        $params.ContentType = 'application/json'
    }
    try {
        $r = Invoke-WebRequest @params
        return @{ Status = [int]$r.StatusCode; Body = [string]$r.Content; Headers = $r.Headers }
    } catch [System.Net.WebException] {
        $resp = $_.Exception.Response
        if ($null -eq $resp) { throw }
        $reader = New-Object System.IO.StreamReader($resp.GetResponseStream())
        $text = $reader.ReadToEnd()
        $reader.Close()
        return @{ Status = [int]$resp.StatusCode; Body = $text; Headers = $resp.Headers }
    }
}

# Stops the process and every descendant, using only PIDs that this script started.
function Stop-Tree([int]$RootPid) {
    $children = Get-CimInstance Win32_Process -Filter "ParentProcessId = $RootPid" -ErrorAction SilentlyContinue
    foreach ($child in $children) { Stop-Tree ([int]$child.ProcessId) }
    Stop-Process -Id $RootPid -Force -ErrorAction SilentlyContinue
}

function Start-Logged([string]$File, [string]$ArgumentLine, [string]$Name) {
    $out = Join-Path $WorkDir "$Name.out.log"
    $err = Join-Path $WorkDir "$Name.err.log"
    $p = Start-Process -FilePath $File -ArgumentList $ArgumentLine -WorkingDirectory $RepoRoot -PassThru `
        -RedirectStandardOutput $out -RedirectStandardError $err -WindowStyle Hidden
    $script:Started.Add($p.Id)
    Log "started $Name (PID $($p.Id))"
    return @{ Process = $p; Out = $out; Err = $err }
}

function Wait-ForUrl([string]$Url, $Proc, [int]$TimeoutSeconds) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if ($Proc.HasExited) { return $false }
        try {
            $r = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2
            if ($r.StatusCode -eq 200) { return $true }
        } catch { }
        Start-Sleep -Milliseconds 300
    }
    return $false
}

function Test-Api([string]$Base, [string]$Label, [string]$Title) {
    $created = Invoke-Http 'POST' "$Base/api/notes" ('{"title":"' + $Title + '","description":"smoke description"}')
    Check "$Label POST /api/notes returns 201" ($created.Status -eq 201) "status=$($created.Status)"
    $id = $null
    if ($created.Status -eq 201) { $id = ($created.Body | ConvertFrom-Json).id }

    $list = Invoke-Http 'GET' "$Base/api/notes"
    Check "$Label GET /api/notes returns 200 and contains the note" `
        (($list.Status -eq 200) -and ($list.Body -like "*$Title*")) "status=$($list.Status)"

    $page = Invoke-Http 'GET' "$Base/"
    Check "$Label GET / returns 200 with the page" (($page.Status -eq 200) -and ($page.Body -like '*<title>Notes</title>*'))
    Check "$Label GET / carries a Content-Security-Policy header" ([bool]$page.Headers['Content-Security-Policy'])

    $bad = Invoke-Http 'POST' "$Base/api/notes" '{"title":"   ","description":"x"}'
    Check "$Label invalid POST returns 400" ($bad.Status -eq 400) "status=$($bad.Status)"

    $unknown = Invoke-Http 'GET' "$Base/api/unknown"
    Check "$Label unknown path returns 404" ($unknown.Status -eq 404) "status=$($unknown.Status)"

    $after = Invoke-Http 'GET' "$Base/api/notes"
    Check "$Label server still answers after the error requests" ($after.Status -eq 200)
    return $id
}

$exitCode = 1
try {
    Log "work dir: $WorkDir"
    Log "database: $DbUrl"

    # --- 1. package ---------------------------------------------------------------------------------------
    Log 'running: mvn -q clean package -DskipTests'
    Push-Location $RepoRoot
    try {
        & mvn -q clean package -DskipTests 2>&1 | ForEach-Object { Add-Content -Path $LogFile -Value $_ }
        $mvnExit = $LASTEXITCODE
    } finally { Pop-Location }
    Check 'mvn clean package exit code 0' ($mvnExit -eq 0) "exit=$mvnExit"
    Check 'repackaged jar exists' (Test-Path $Jar)
    if ($mvnExit -ne 0 -or -not (Test-Path $Jar)) { throw 'package failed' }

    # --- 2. java -jar ---------------------------------------------------------------------------------------
    $port = Get-FreePort
    $base = "http://127.0.0.1:$port"
    $jarArgs = "-jar `"$Jar`" --spring.datasource.url=$DbUrl --server.port=$port"
    Log "running: java $jarArgs"
    $run1 = Start-Logged 'java' $jarArgs 'jar-run-1'
    $up = Wait-ForUrl "$base/api/notes" $run1.Process 90
    Check 'java -jar starts and answers' $up
    if (-not $up) { throw 'jar did not start' }
    $id = Test-Api $base 'jar' 'smoke note one'
    Stop-Tree $run1.Process.Id
    $run1.Process.WaitForExit(15000) | Out-Null

    # --- 3. restart on the same database ----------------------------------------------------------------------
    $run2 = Start-Logged 'java' $jarArgs 'jar-run-2'
    $up2 = Wait-ForUrl "$base/api/notes" $run2.Process 90
    Check 'java -jar restarts on the same database' $up2
    if ($up2) {
        $list = Invoke-Http 'GET' "$base/api/notes"
        Check 'note created before the restart is still there' ($list.Body -like '*smoke note one*')
    }
    Stop-Tree $run2.Process.Id
    $run2.Process.WaitForExit(15000) | Out-Null

    # --- 4. port already in use -------------------------------------------------------------------------------
    $busyPort = Get-FreePort
    $blocker = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, $busyPort)
    $blocker.Start()
    try {
        $busyArgs = "-jar `"$Jar`" --spring.datasource.url=$DbUrl --server.port=$busyPort"
        $busy = Start-Logged 'java' $busyArgs 'jar-port-busy'
        $exited = $busy.Process.WaitForExit(60000)
        Check 'start on an occupied port exits' $exited
        if ($exited) {
            Check 'occupied port gives a non-zero exit code' ($busy.Process.ExitCode -ne 0) "exit=$($busy.Process.ExitCode)"
            $text = (Get-Content $busy.Out -Raw -ErrorAction SilentlyContinue) + (Get-Content $busy.Err -Raw -ErrorAction SilentlyContinue)
            Check 'occupied port message says "already in use"' ($text -match 'already in use')
        } else {
            Stop-Tree $busy.Process.Id
        }
    } finally { $blocker.Stop() }

    # --- 5. mvn spring-boot:run ---------------------------------------------------------------------------------
    $mvnCmd = (Get-Command mvn).Source
    $port2 = Get-FreePort
    $base2 = "http://127.0.0.1:$port2"
    $runArgs = "-q spring-boot:run `"-Dspring-boot.run.arguments=--spring.datasource.url=$DbUrl --server.port=$port2`""
    Log "running: mvn $runArgs"
    $mvnRun = Start-Logged $mvnCmd $runArgs 'spring-boot-run'
    $up3 = Wait-ForUrl "$base2/api/notes" $mvnRun.Process 180
    Check 'mvn spring-boot:run starts and answers' $up3
    if ($up3) {
        $list = Invoke-Http 'GET' "$base2/api/notes"
        Check 'spring-boot:run sees the note written by the jar run (same database)' ($list.Body -like '*smoke note one*')
        Test-Api $base2 'spring-boot:run' 'smoke note two' | Out-Null
    }
    Stop-Tree $mvnRun.Process.Id
    $mvnRun.Process.WaitForExit(15000) | Out-Null

    if ($script:Failures.Count -eq 0) { $exitCode = 0 }
}
catch {
    Log "ERROR $($_.Exception.Message)"
    $script:Failures.Add("script error: $($_.Exception.Message)")
}
finally {
    # Safety net: stop only the processes this script started.
    foreach ($startedPid in $script:Started) { Stop-Tree $startedPid }
    Log ("checks run: {0}, failed: {1}" -f $script:Checks, $script:Failures.Count)
    foreach ($f in $script:Failures) { Log "  failed: $f" }
    $targetDir = Join-Path $RepoRoot 'target'
    if (Test-Path $targetDir) { Copy-Item -Path $LogFile -Destination (Join-Path $targetDir 'smoke-test.log') -Force }
    Start-Sleep -Milliseconds 500
    Remove-Item -Recurse -Force -Path $WorkDir -ErrorAction SilentlyContinue
}
exit $exitCode
