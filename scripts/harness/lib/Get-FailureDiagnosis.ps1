param([switch]$SelfTest)

function Get-FailureDiagnosis {
    param([string]$Output)
    $o = $Output.ToLower()

    $codeSigs = @(
        'unresolved reference',
        'compilation failed',
        'compiledebugkotlin',
        '> task :app:compile',
        'ksp failed',
        'unit test',
        'tests failed',
        'assertionerror'
    )
    foreach ($s in $codeSigs) { if ($o.Contains($s)) { return @{ Class = 'code'; Recovery = 'none' } } }

    if ($o.Contains('ebusy') -or $o.Contains('being used by another process') -or $o.Contains('unable to delete')) {
        return @{ Class = 'env'; Recovery = 'Clear-LockedBuildDir' }
    }
    if ($o.Contains('device offline') -or $o.Contains('device unauthorized') -or $o.Contains('no devices/emulators') -or $o.Contains('install_failed')) {
        return @{ Class = 'env'; Recovery = 'Confirm-Device' }
    }
    if ($o.Contains('unable to connect to daemon') -or $o.Contains('cannot connect') -or $o.Contains('address already in use') -or $o.Contains('adb')) {
        return @{ Class = 'env'; Recovery = 'Reset-AdbServer' }
    }
    return @{ Class = 'env'; Recovery = 'Preflight' }
}

if ($SelfTest) {
    $cases = @(
        @{ In = "e: Main.kt: unresolved reference: foo"; Class = 'code'; Rec = 'none' },
        @{ In = "> Task :app:compileDebugKotlin FAILED"; Class = 'code'; Rec = 'none' },
        @{ In = "java.io.IOException: EBUSY: resource busy"; Class = 'env'; Rec = 'Clear-LockedBuildDir' },
        @{ In = "Unable to delete directory build\app"; Class = 'env'; Rec = 'Clear-LockedBuildDir' },
        @{ In = "error: device offline"; Class = 'env'; Rec = 'Confirm-Device' },
        @{ In = "INSTALL_FAILED_INSUFFICIENT_STORAGE"; Class = 'env'; Rec = 'Confirm-Device' },
        @{ In = "adb: unable to connect to daemon"; Class = 'env'; Rec = 'Reset-AdbServer' },
        @{ In = "bind: address already in use"; Class = 'env'; Rec = 'Reset-AdbServer' },
        @{ In = "some unrecognized noise"; Class = 'env'; Rec = 'Preflight' }
    )
    foreach ($c in $cases) {
        $d = Get-FailureDiagnosis $c.In
        if ($d.Class -ne $c.Class -or $d.Recovery -ne $c.Rec) {
            throw "SelfTest FAIL Get-FailureDiagnosis: '$($c.In)' -> $($d.Class)/$($d.Recovery), expected $($c.Class)/$($c.Rec)"
        }
    }
    Write-Host 'SelfTest PASS Get-FailureDiagnosis'
}
