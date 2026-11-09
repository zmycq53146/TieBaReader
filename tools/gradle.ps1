# Runs Gradle with output redirected to a file, plus total/idle watchdogs.
#
# Usage:
#   .\tools\gradle.ps1 :app:assembleDebug --offline
#   .\tools\gradle.ps1 -TimeoutSeconds 900 -IdleSeconds 300 :app:assembleDebug
#   .\tools\gradle.ps1 -UseDaemon :app:compileDebugKotlin
#
# By default this runs without the Gradle daemon and with in-process Kotlin
# compilation. On Windows a long-lived daemon inherits the caller's stdout
# handle; if that caller is a captured pipe (CI, editor, agent), the daemon
# keeps the pipe open long after "BUILD SUCCESSFUL"/"BUILD FAILED" and the
# caller waits for its own timeout. A self-contained process tree exits and
# releases the pipe. -UseDaemon trades that safety for faster incremental
# builds; the watchdogs still kill stuck builds.

$ErrorActionPreference = 'Stop'

$timeoutSeconds = 600
$idleSeconds = 300
$useDaemon = $false
$gradleArgs = New-Object System.Collections.Generic.List[string]

$index = 0
while ($index -lt $args.Count) {
    $arg = [string]$args[$index]
    switch -Regex ($arg) {
        '^--?(TimeoutSeconds|timeout-seconds)$' {
            $index++
            if ($index -ge $args.Count) { throw 'Missing value for -TimeoutSeconds' }
            $timeoutSeconds = [int]$args[$index]
        }
        '^--?(IdleSeconds|idle-seconds)$' {
            $index++
            if ($index -ge $args.Count) { throw 'Missing value for -IdleSeconds' }
            $idleSeconds = [int]$args[$index]
        }
        '^--?(UseDaemon|use-daemon|Daemon|daemon)$' {
            $useDaemon = $true
        }
        default {
            $gradleArgs.Add($arg)
        }
    }
    $index++
}

function ConvertTo-CmdArg([string]$value) {
    if ($value -match '\s') {
        return '"' + ($value -replace '"', '""') + '"'
    }
    return $value
}

function Start-CmdScript([string]$scriptPath) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $env:ComSpec
    $psi.Arguments = '/d /c call "' + $scriptPath + '"'
    $psi.WorkingDirectory = $repoRoot
    $psi.UseShellExecute = $false
    $psi.CreateNoWindow = $true
    # Give the child its own pipes instead of inheriting the caller's console.
    # Gradle daemons inherit these handles; without this they keep the caller's
    # stdout pipe open even after the build has already finished.
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $psi
    if (-not $process.Start()) {
        throw "Failed to start $scriptPath"
    }
    $process.BeginOutputReadLine()
    $process.BeginErrorReadLine()
    return $process
}

$repoRoot = Split-Path -Parent $PSScriptRoot
$logDir = Join-Path $repoRoot 'build-logs'
if (-not (Test-Path -LiteralPath $logDir)) {
    New-Item -ItemType Directory -Path $logDir | Out-Null
}
$gradleDir = Join-Path $repoRoot '.gradle'
if (-not (Test-Path -LiteralPath $gradleDir)) {
    New-Item -ItemType Directory -Path $gradleDir | Out-Null
}

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$logPath = Join-Path $logDir "gradle-$stamp.log"
$shPath = Join-Path ([System.IO.Path]::GetTempPath()) "tieba-gradle-$stamp-$PID.cmd"

$lockPath = Join-Path $gradleDir 'opencode-build.lock'
$lock = $null
try {
    $lock = [System.IO.File]::Open(
        $lockPath,
        [System.IO.FileMode]::OpenOrCreate,
        [System.IO.FileAccess]::ReadWrite,
        [System.IO.FileShare]::None
    )
} catch {
    Write-Host "[gradle] another build is already running (lock: $lockPath)" -ForegroundColor Yellow
    exit 2
}

$exitCode = 1
$process = $null
try {
    $argLine = ($gradleArgs | ForEach-Object { ConvertTo-CmdArg $_ }) -join ' '
    $consoleArgs = '--console=plain --stacktrace'
    if ($useDaemon) {
        $consoleArgs += ' -Pkotlin.compiler.execution.strategy=daemon'
    } else {
        $consoleArgs += ' --no-daemon -Pkotlin.compiler.execution.strategy=in-process'
    }

    $scriptLines = @(
        '@echo off',
        ('cd /d "' + $repoRoot + '"'),
        ('call gradlew.bat ' + $consoleArgs + ' ' + $argLine + ' > "' + $logPath + '" 2>&1'),
        'exit /b %ERRORLEVEL%'
    )
    [System.IO.File]::WriteAllLines($shPath, $scriptLines, [System.Text.Encoding]::Default)

    $started = Get-Date
    $process = Start-CmdScript $shPath

    $lastLength = -1
    $lastChange = Get-Date
    $timedOut = $false
    $reason = ''

    while (-not $process.HasExited) {
        Start-Sleep -Milliseconds 1000
        $length = 0
        if (Test-Path -LiteralPath $logPath) {
            $length = (Get-Item -LiteralPath $logPath).Length
        }
        if ($length -ne $lastLength) {
            $lastLength = $length
            $lastChange = Get-Date
        }
        if ($timeoutSeconds -gt 0 -and ((Get-Date) - $started).TotalSeconds -ge $timeoutSeconds) {
            $timedOut = $true
            $reason = "total timeout ${timeoutSeconds}s"
            break
        }
        if ($idleSeconds -gt 0 -and ((Get-Date) - $lastChange).TotalSeconds -ge $idleSeconds) {
            $timedOut = $true
            $reason = "no output for ${idleSeconds}s"
            break
        }
    }

    if ($timedOut) {
        Write-Host "[gradle] killed: $reason" -ForegroundColor Yellow
        & taskkill /PID $process.Id /T /F 2>&1 | Out-Null
        if ($useDaemon) {
            try {
                $stopScript = Join-Path ([System.IO.Path]::GetTempPath()) "tieba-gradle-stop-$stamp-$PID.cmd"
                [System.IO.File]::WriteAllLines(
                    $stopScript,
                    @(
                        '@echo off',
                        ('cd /d "' + $repoRoot + '"'),
                        'call gradlew.bat --stop',
                        'exit /b %ERRORLEVEL%'
                    ),
                    [System.Text.Encoding]::Default
                )
                $stopProcess = Start-CmdScript $stopScript
                if (-not $stopProcess.WaitForExit(20000)) {
                    & taskkill /PID $stopProcess.Id /T /F 2>&1 | Out-Null
                }
                Remove-Item -LiteralPath $stopScript -Force -ErrorAction SilentlyContinue
            } catch {
            }
        }
        $exitCode = 124
    } else {
        $exitCode = $process.ExitCode
    }

    if (Test-Path -LiteralPath $logPath) {
        $lines = @(Get-Content -LiteralPath $logPath)
        if ($lines.Count -gt 120) {
            $lines = $lines[($lines.Count - 120)..($lines.Count - 1)]
        }
        if ($lines.Count -gt 0) {
            $lines | Write-Output
        }
        Write-Host ''
    }
    Write-Host "[gradle] exit=$exitCode log=$logPath" -ForegroundColor DarkGray
} finally {
    if ($process) {
        try { $process.Dispose() } catch { }
    }
    if ($lock) { $lock.Dispose() }
    if (Test-Path -LiteralPath $shPath) {
        Remove-Item -LiteralPath $shPath -Force -ErrorAction SilentlyContinue
    }
}

exit $exitCode
