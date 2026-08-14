# Self-Healing Android Build Harness

Pre-flight checks + auto-recovery around the Android Gradle build. Runs recovery
before every build, and on failure classifies environmental vs. code, recovers
the environment, and retries up to twice. Every recovery command is a committed,
self-tested script invoked by name -- no command is string-built at runtime.

## Usage

```powershell
pwsh scripts/harness/build.ps1                    # default task :app:assembleDebug
pwsh scripts/harness/build.ps1 installDebug       # build + install (adds device check)
```

```bash
bash scripts/harness/build.sh                     # default task :app:assembleDebug
bash scripts/harness/build.sh installDebug
```

PowerShell is primary (Windows dev box). The `.sh` mirror is for the Bash tool,
CI, and the future iOS-on-mac port. Behavior is identical.

## Pre-flight (before every build)

1. Kill orphaned `qemu-system-*` / `emulator` / `crashpad_handler` processes.
2. Reset the adb server; warn if `ANDROID_ADB_SERVER_PORT` / `ADB_SERVER_SOCKET`
   overrides the expected port 5037.
3. Clear `EBUSY`-locked `android/app/build` and `android/build` (stops the Gradle
   daemon first, then retry-delete with backoff).
4. For install/connected tasks only: confirm a device is online and
   `sys.boot_completed == 1` within the boot timeout.

## Failure diagnosis (env vs. code)

| Signature in Gradle output | Class | Recovery |
| --- | --- | --- |
| `EBUSY`, being used by another process, unable to delete | env | clear locked build dir |
| device offline/unauthorized, no devices, `INSTALL_FAILED` | env | confirm device (+ kill orphans) |
| unable to connect to daemon, address already in use, `adb` | env | reset adb server |
| unresolved reference, compilation failed, compile task FAILED, unit test | code | none -- stop, surface output |
| unmatched | env | full preflight |

Code-class failures stop immediately (no retry). Env-class failures run the
mapped recovery and retry, up to `MaxRetries` (default 2).

## Files

- `build.ps1` / `build.sh` -- orchestrator (entry point).
- `config.ps1` / `config.sh` -- ports, timeouts, retries, paths.
- `lib/` -- one recovery per file, each with a self-test.
- `Test-Harness.ps1` / `test-harness.sh` -- run every self-test.

## Verify

```powershell
pwsh scripts/harness/Test-Harness.ps1
```

```bash
bash scripts/harness/test-harness.sh
```

Self-tests check pure logic (diagnosis table, retry/backoff cap, device-string
parsing, process-name matching, port-override detection) with no SDK, emulator,
or adb present. All scripts detect-and-skip when `adb` / `gradlew` is absent, so
the harness never runs a half-formed command on a box without the Android SDK.

## Run log

Each preflight, failure class, and recovery is appended as JSONL to
`.claude/state/harness-build-progress.json` via the repo's existing
`.claude/skills/audit/write-checkpoint.js` (skipped if `node` is absent). The
file is gitignored (`.claude/state/*-progress.*`) and deleted on a clean build.
