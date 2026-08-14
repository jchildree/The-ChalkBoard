$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..' '..')).Path

$HarnessConfig = @{
    RepoRoot       = $RepoRoot
    AndroidDir     = Join-Path $RepoRoot 'android'
    Gradlew        = Join-Path $RepoRoot 'android\gradlew.bat'
    BuildDirs      = @(
        (Join-Path $RepoRoot 'android\app\build'),
        (Join-Path $RepoRoot 'android\build')
    )
    AdbPort        = 5037
    BootTimeoutSec = 180
    MaxRetries     = 2
    OrphanNames    = @('qemu-system', 'emulator', 'crashpad_handler')
    StateFile      = Join-Path $RepoRoot '.claude\state\harness-build-progress.json'
    CheckpointJs   = Join-Path $RepoRoot '.claude\skills\audit\write-checkpoint.js'
}
