param([switch]$SelfTest)

function Invoke-RetryDelete {
    param([scriptblock]$Attempt, [int]$MaxTries = 3, [int]$BackoffMs = 200)
    for ($i = 1; $i -le $MaxTries; $i++) {
        if (& $Attempt $i) { return $true }
        if ($i -lt $MaxTries) { Start-Sleep -Milliseconds ($BackoffMs * $i) }
    }
    return $false
}

function Clear-LockedBuildDir {
    param([string[]]$Dirs, [string]$Gradlew)
    if ($Gradlew -and (Test-Path $Gradlew)) { & $Gradlew --stop 2>&1 | Out-Null }
    $allOk = $true
    foreach ($d in $Dirs) {
        if (-not (Test-Path $d)) { continue }
        $ok = Invoke-RetryDelete -Attempt {
            param($try)
            try { Remove-Item -Recurse -Force $d -ErrorAction Stop; return $true }
            catch { Write-Host "[clear-lock] try $try failed on $d"; return $false }
        }
        if (-not $ok) { Write-Warning "[clear-lock] could not delete $d"; $allOk = $false }
    }
    return $allOk
}

if ($SelfTest) {
    $script:calls = 0
    $r = Invoke-RetryDelete -Attempt { param($t) $script:calls++; return ($script:calls -ge 2) } -MaxTries 3 -BackoffMs 5
    if (-not $r) { throw 'SelfTest FAIL Clear-LockedBuildDir: should converge by try 2' }
    if ($script:calls -ne 2) { throw "SelfTest FAIL Clear-LockedBuildDir: expected 2 calls, got $script:calls" }

    $script:calls2 = 0
    $r2 = Invoke-RetryDelete -Attempt { param($t) $script:calls2++; return $false } -MaxTries 3 -BackoffMs 5
    if ($r2) { throw 'SelfTest FAIL Clear-LockedBuildDir: always-fail should return false' }
    if ($script:calls2 -ne 3) { throw "SelfTest FAIL Clear-LockedBuildDir: expected cap 3, got $script:calls2" }
    Write-Host 'SelfTest PASS Clear-LockedBuildDir'
}
