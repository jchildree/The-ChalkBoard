test_port_config_ok() {
    local expected="$1" override="${2:-}"
    [[ -n "$override" && "$override" != "$expected" ]] && return 1
    return 0
}

reset_adb_server() {
    local expected="${1:-5037}"
    test_port_config_ok "$expected" "${ANDROID_ADB_SERVER_PORT:-}" \
        || echo "[reset-adb] WARNING ANDROID_ADB_SERVER_PORT=${ANDROID_ADB_SERVER_PORT:-} overrides expected $expected"
    [[ -n "${ADB_SERVER_SOCKET:-}" ]] && echo "[reset-adb] WARNING ADB_SERVER_SOCKET set: ${ADB_SERVER_SOCKET}"
    command -v adb >/dev/null 2>&1 || { echo '[reset-adb] adb not found; skip'; return 0; }
    adb kill-server >/dev/null 2>&1 || true
    adb start-server >/dev/null 2>&1 || true
    echo '[reset-adb] adb server restarted'
}

_selftest() {
    test_port_config_ok 5037 5038 && { echo 'SelfTest FAIL reset-adb-server'; exit 1; }
    test_port_config_ok 5037 "" || { echo 'SelfTest FAIL reset-adb-server'; exit 1; }
    test_port_config_ok 5037 5037 || { echo 'SelfTest FAIL reset-adb-server'; exit 1; }
    echo 'SelfTest PASS reset-adb-server'
}

if [[ "${BASH_SOURCE[0]}" == "${0}" ]]; then
    case "${1:-}" in --self-test) _selftest ;; esac
fi
