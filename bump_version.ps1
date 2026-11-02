param(
    [string]$GradleFile = (Join-Path $PSScriptRoot "app\build.gradle.kts"),
    [string]$OutputFile = ""
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath $GradleFile)) {
    Write-Error "Gradle file not found: $GradleFile"
    exit 1
}

$content = Get-Content -LiteralPath $GradleFile -Raw -Encoding UTF8

$codeMatch = [regex]::Match($content, '(?m)^(\s*versionCode\s*=\s*)(\d+)')
$nameMatch = [regex]::Match($content, '(?m)^(\s*versionName\s*=\s*")(\d+)\.(\d+)\.(\d+)(")')

if (-not $codeMatch.Success) {
    Write-Error "versionCode not found in $GradleFile"
    exit 1
}

if (-not $nameMatch.Success) {
    Write-Error "versionName not found in x.y.z format in $GradleFile"
    exit 1
}

$oldCode = [int]$codeMatch.Groups[2].Value
$newCode = $oldCode + 1
$part0 = [int]$nameMatch.Groups[2].Value
$part1 = [int]$nameMatch.Groups[3].Value
$part2 = [int]$nameMatch.Groups[4].Value
$oldName = "$part0.$part1.$part2"
$newName = "$part0.$part1.$($part2 + 1)"

$content = [regex]::Replace($content, '(?m)^(\s*versionCode\s*=\s*)(\d+)', {
    param($m)
    $m.Groups[1].Value + $newCode
})

$content = [regex]::Replace($content, '(?m)^(\s*versionName\s*=\s*")(\d+)\.(\d+)\.(\d+)(")', {
    param($m)
    $m.Groups[1].Value + $m.Groups[2].Value + "." + $m.Groups[3].Value + "." + ([int]$m.Groups[4].Value + 1) + $m.Groups[5].Value
})

$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($GradleFile, $content, $utf8NoBom)

if ($OutputFile) {
    [System.IO.File]::WriteAllText($OutputFile, "$newName $newCode", $utf8NoBom)
}

Write-Output "Version bumped: $oldName ($oldCode) -> $newName ($newCode)"
exit 0
