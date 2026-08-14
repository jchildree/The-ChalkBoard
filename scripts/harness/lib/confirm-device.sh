test_device_alive() {
    local devices="$1" boot="$2"
    echo "$devices" | grep -E '\bdevice\b' | grep -vq 'List of devices' || return 1
    [[ "$(echo -n "$boot" | tr -d '[:space:]')" == "1" ]]
}

confirm_device() {
    local timeout="${1:-180}"
    command -v adb >/dev/null 2>&1 || { echo '[confirm-device] adb not found; skip'; return 0; }
    local devices; devices="$(adb devices 2>&1)"
    echo "$devices" | grep -E '\bdevice\b' | grep -vq 'List of devices' \
        || { echo '[confirm-device] no online device'; return 1; }
    local end=$((SECONDS + timeout)) boot
    while [[ $SECONDS -lt $end ]]; do
        boot="$(adb shell getprop sys.boot_completed 2>&1)"
        test_device_alive "$devices" "$boot" && { echo '[confirm-device] device booted'; return 0; }
        sleep 3
    done
    echo '[confirm-device] timed out waiting for boot'
    return 1
}

_selftest() {
    test_device_alive "$(printf 'List of devices attached\nemulator-5554\tdevice')" '1' \
        || { echo 'SelfTest FAIL confirm-device'; exit 1; }
    test_device_alive "$(printf 'List of devices attached\nemulator-5554\tdevice')" '0' \
        && { echo 'SelfTest FAIL confirm-device'; exit 1; }
    test_device_alive "$(printf 'List of devices attached\nemulator-5554\toffline')" '1' \
        && { echo 'SelfTest FAIL confirm-device'; exit 1; }
    test_device_alive "$(printf 'List of devices attached\n')" '1' \
        && { echo 'SelfTest FAIL confirm-device'; exit 1; }
    echo 'SelfTest PASS confirm-device'
}

if [[ "${BASH_SOURCE[0]}" == "${0}" ]]; then
    case "${1:-}" in --self-test) _selftest ;; esac
fi
