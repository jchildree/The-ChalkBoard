param([switch]$SelfTest)

function Test-IsOrphanProcessName {
    param([string]$Name, [string[]]$Patterns)
    foreach ($p in $Patterns) { if ($Name -like "*$p*") { return $true } }
    return $false
}

function Stop-OrphanEmulators {
    param([string[]]$Patterns = @('qemu-system', 'emulator', 'crashpad_handler'))
    $killed = @()
    try {
        $procs = Get-CimInstance Win32_Process -ErrorAction Stop
    } catch {
        Write-Host '[kill-orphans] cannot query processes; skip'
        return $killed
    }
    foreach ($proc in $procs) {
        if (Test-IsOrphanProcessName $proc.Name $Patterns) {
            try {
                Stop-Process -Id $proc.ProcessId -Force -ErrorAction Stop
                $killed += $proc.Name
            } catch {}
        }
    }
    Write-Host "[kill-orphans] killed $($killed.Count) process(es)"
    return $killed
}

if ($SelfTest) {
    $fake = @('qemu-system-x86_64', 'emulator64-crash-service', 'notepad', 'crashpad_handler', 'adb')
    $matched = @($fake | Where-Object { Test-IsOrphanProcessName $_ @('qemu-system', 'emulator', 'crashpad_handler') })
    $expected = 'qemu-system-x86_64,emulator64-crash-service,crashpad_handler'
    if (($matched -join ',') -ne $expected) {
        throw "SelfTest FAIL Stop-OrphanEmulators: matched=$($matched -join ',')"
    }
    Write-Host 'SelfTest PASS Stop-OrphanEmulators'
}
