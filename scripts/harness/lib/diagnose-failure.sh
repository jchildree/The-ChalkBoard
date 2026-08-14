get_failure_diagnosis() {
    local o; o="$(printf '%s' "$1" | tr '[:upper:]' '[:lower:]')"
    case "$o" in
        *"unresolved reference"*|*"compilation failed"*|*"compiledebugkotlin"*|*"> task :app:compile"*|*"ksp failed"*|*"unit test"*|*"tests failed"*|*assertionerror*)
            echo "code none"; return ;;
    esac
    case "$o" in
        *ebusy*|*"being used by another process"*|*"unable to delete"*)
            echo "env clear-locked-build-dir"; return ;;
        *"device offline"*|*"device unauthorized"*|*"no devices/emulators"*|*install_failed*)
            echo "env confirm-device"; return ;;
        *"unable to connect to daemon"*|*"cannot connect"*|*"address already in use"*|*adb*)
            echo "env reset-adb-server"; return ;;
    esac
    echo "env preflight"
}

_selftest() {
    local fail=0
    _check() {
        local got; got="$(get_failure_diagnosis "$1")"
        [[ "$got" == "$2" ]] || { echo "FAIL: '$1' -> '$got', expected '$2'"; fail=1; }
    }
    _check "e: Main.kt: unresolved reference: foo" "code none"
    _check "> Task :app:compileDebugKotlin FAILED" "code none"
    _check "java.io.IOException: EBUSY: resource busy" "env clear-locked-build-dir"
    _check "Unable to delete directory build/app" "env clear-locked-build-dir"
    _check "error: device offline" "env confirm-device"
    _check "INSTALL_FAILED_INSUFFICIENT_STORAGE" "env confirm-device"
    _check "adb: unable to connect to daemon" "env reset-adb-server"
    _check "bind: address already in use" "env reset-adb-server"
    _check "some unrecognized noise" "env preflight"
    [[ $fail -eq 0 ]] || { echo 'SelfTest FAIL diagnose-failure'; exit 1; }
    echo 'SelfTest PASS diagnose-failure'
}

if [[ "${BASH_SOURCE[0]}" == "${0}" ]]; then
    case "${1:-}" in --self-test) _selftest ;; esac
fi
