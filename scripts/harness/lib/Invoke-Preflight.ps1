param([switch]$SelfTest)

function Invoke-Preflight {
    param([hashtable]$Config, [switch]$IncludeDevice)
    Stop-OrphanEmulators -Patterns $Config.OrphanNames | Out-Null
    Reset-AdbServer -ExpectedPort $Config.AdbPort | Out-Null
    Clear-LockedBuildDir -Dirs $Config.BuildDirs -Gradlew $Config.Gradlew | Out-Null
    if ($IncludeDevice) { Confirm-Device -TimeoutSec $Config.BootTimeoutSec | Out-Null }
}

if ($SelfTest) {
    if (-not (Get-Command Invoke-Preflight -ErrorAction SilentlyContinue)) {
        throw 'SelfTest FAIL Invoke-Preflight: not defined'
    }
    Write-Host 'SelfTest PASS Invoke-Preflight'
}
