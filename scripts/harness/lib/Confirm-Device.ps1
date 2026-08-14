param([switch]$SelfTest)

function Test-DeviceAlive {
    param([string]$DevicesOutput, [string]$BootCompleted)
    $online = @($DevicesOutput -split "`n" | Where-Object {
        $_ -match '\bdevice\b' -and $_ -notmatch 'List of devices'
    })
    if ($online.Count -eq 0) { return $false }
    return ($BootCompleted.Trim() -eq '1')
}

function Confirm-Device {
    param([int]$TimeoutSec = 180)
    $adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
    if (-not $adb) { Write-Host '[confirm-device] adb not found; skip'; return $false }

    $devices = (& $adb devices 2>&1 | Out-String)
    $online = @($devices -split "`n" | Where-Object {
        $_ -match '\bdevice\b' -and $_ -notmatch 'List of devices'
    })
    if ($online.Count -eq 0) { Write-Warning '[confirm-device] no online device'; return $false }

    $end = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $end) {
        $boot = (& $adb shell getprop sys.boot_completed 2>&1 | Out-String)
        if (Test-DeviceAlive $devices $boot) { Write-Host '[confirm-device] device booted'; return $true }
        Start-Sleep -Seconds 3
    }
    Write-Warning '[confirm-device] timed out waiting for boot'
    return $false
}

if ($SelfTest) {
    $out = "List of devices attached`nemulator-5554`tdevice"
    if (-not (Test-DeviceAlive $out '1')) { throw 'SelfTest FAIL Confirm-Device: booted device should be alive' }
    if (Test-DeviceAlive $out '0') { throw 'SelfTest FAIL Confirm-Device: boot=0 should be dead' }
    $off = "List of devices attached`nemulator-5554`toffline"
    if (Test-DeviceAlive $off '1') { throw 'SelfTest FAIL Confirm-Device: offline should be dead' }
    $none = "List of devices attached`n"
    if (Test-DeviceAlive $none '1') { throw 'SelfTest FAIL Confirm-Device: no device should be dead' }
    Write-Host 'SelfTest PASS Confirm-Device'
}
