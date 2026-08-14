param(
    [string]$Task = ':app:assembleDebug',
    [int]$MaxRetries = -1
)

$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\config.ps1"
Get-ChildItem "$PSScriptRoot\lib" -Filter '*.ps1' | ForEach-Object { . $_.FullName }

if ($MaxRetries -lt 0) { $MaxRetries = $HarnessConfig.MaxRetries }

function Write-HarnessLog {
    param([string]$Status, [int]$Count)
    if (-not (Test-Path $HarnessConfig.CheckpointJs)) { return }
    if (-not (Get-Command node -ErrorAction SilentlyContinue)) { return }
    & node $HarnessConfig.CheckpointJs $HarnessConfig.StateFile harness-build $Status $Count 2>&1 | Out-Null
}

$gradlew = $HarnessConfig.Gradlew
if (-not (Test-Path $gradlew)) {
    Write-Host "[build] gradlew not found at $gradlew; tool absent, exit clean"
    exit 0
}

$needsDevice = $Task -match 'install|connected'

for ($attempt = 0; $attempt -le $MaxRetries; $attempt++) {
    Write-Host "[build] attempt $attempt : preflight"
    Invoke-Preflight -Config $HarnessConfig -IncludeDevice:$needsDevice
    Write-HarnessLog 'preflight' $attempt

    Write-Host "[build] gradle $Task"
    Push-Location $HarnessConfig.AndroidDir
    $log = (& $gradlew $Task 2>&1 | Out-String)
    $code = $LASTEXITCODE
    Pop-Location
    Write-Host $log

    if ($code -eq 0) {
        Write-Host '[build] SUCCESS'
        Write-HarnessLog 'done' $attempt
        if (Test-Path $HarnessConfig.StateFile) { Remove-Item $HarnessConfig.StateFile -Force }
        exit 0
    }

    $diag = Get-FailureDiagnosis $log
    Write-Host "[build] FAILED class=$($diag.Class) recovery=$($diag.Recovery)"
    Write-HarnessLog "fail-$($diag.Class)-$($diag.Recovery)" $attempt

    if ($diag.Class -eq 'code') {
        Write-Host '[build] code failure -- not retrying'
        exit 1
    }
    if ($attempt -ge $MaxRetries) {
        Write-Host '[build] retries exhausted'
        exit 1
    }

    switch ($diag.Recovery) {
        'Clear-LockedBuildDir' { Clear-LockedBuildDir -Dirs $HarnessConfig.BuildDirs -Gradlew $gradlew | Out-Null }
        'Confirm-Device'       { Stop-OrphanEmulators -Patterns $HarnessConfig.OrphanNames | Out-Null; Confirm-Device -TimeoutSec $HarnessConfig.BootTimeoutSec | Out-Null }
        'Reset-AdbServer'      { Reset-AdbServer -ExpectedPort $HarnessConfig.AdbPort | Out-Null }
        default                { Invoke-Preflight -Config $HarnessConfig -IncludeDevice:$needsDevice }
    }
}

exit 1
