$ErrorActionPreference = 'Continue'
$lib = Join-Path $PSScriptRoot 'lib'
$scripts = Get-ChildItem $lib -Filter '*.ps1'
$fail = 0

foreach ($s in $scripts) {
    Write-Host "== $($s.Name) =="
    try { & $s.FullName -SelfTest }
    catch { Write-Host "FAIL: $_"; $fail++ }
}

. "$PSScriptRoot\config.ps1"
$scripts | ForEach-Object { . $_.FullName }

$required = @(
    'Stop-OrphanEmulators',
    'Reset-AdbServer',
    'Clear-LockedBuildDir',
    'Confirm-Device',
    'Get-FailureDiagnosis',
    'Invoke-Preflight'
)
foreach ($fn in $required) {
    if (-not (Get-Command $fn -ErrorAction SilentlyContinue)) {
        Write-Host "FAIL: $fn not defined"; $fail++
    }
}

if ($fail -gt 0) { Write-Host "HARNESS SELFTEST: $fail failure(s)"; exit 1 }
Write-Host 'HARNESS SELFTEST: ALL PASS'
exit 0
