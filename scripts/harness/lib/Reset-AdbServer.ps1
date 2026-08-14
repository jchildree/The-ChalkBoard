param([switch]$SelfTest)

function Test-PortConfigOk {
    param([int]$ExpectedPort, [hashtable]$EnvOverrides)
    $override = $EnvOverrides['ANDROID_ADB_SERVER_PORT']
    if ($override -and [int]$override -ne $ExpectedPort) {
        return @{ Ok = $false; Warning = "ANDROID_ADB_SERVER_PORT=$override overrides expected $ExpectedPort" }
    }
    return @{ Ok = $true; Warning = '' }
}

function Reset-AdbServer {
    param([int]$ExpectedPort = 5037)
    $envs = @{
        ANDROID_ADB_SERVER_PORT = $env:ANDROID_ADB_SERVER_PORT
        ADB_SERVER_SOCKET       = $env:ADB_SERVER_SOCKET
    }
    $cfg = Test-PortConfigOk $ExpectedPort $envs
    if (-not $cfg.Ok) { Write-Warning "[reset-adb] $($cfg.Warning)" }
    if ($env:ADB_SERVER_SOCKET) { Write-Warning "[reset-adb] ADB_SERVER_SOCKET set: $($env:ADB_SERVER_SOCKET)" }

    $adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
    if (-not $adb) { Write-Host '[reset-adb] adb not found; skip'; return $false }
    & $adb kill-server 2>&1 | Out-Null
    & $adb start-server 2>&1 | Out-Null
    Write-Host '[reset-adb] adb server restarted'
    return $true
}

if ($SelfTest) {
    $bad = Test-PortConfigOk 5037 @{ ANDROID_ADB_SERVER_PORT = '5038' }
    if ($bad.Ok) { throw 'SelfTest FAIL Reset-AdbServer: 5038 should be flagged' }
    $good = Test-PortConfigOk 5037 @{ ANDROID_ADB_SERVER_PORT = $null }
    if (-not $good.Ok) { throw 'SelfTest FAIL Reset-AdbServer: null override should pass' }
    $match = Test-PortConfigOk 5037 @{ ANDROID_ADB_SERVER_PORT = '5037' }
    if (-not $match.Ok) { throw 'SelfTest FAIL Reset-AdbServer: matching port should pass' }
    Write-Host 'SelfTest PASS Reset-AdbServer'
}
