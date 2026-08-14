invoke_preflight() {
    local include_device="${1:-0}"
    kill_orphan_emulators
    reset_adb_server "${HARNESS_ADB_PORT:-5037}"
    clear_locked_build_dir "${HARNESS_GRADLEW:-}" "${HARNESS_BUILD_DIRS[@]:-}"
    if [[ "$include_device" == "1" ]]; then confirm_device "${HARNESS_BOOT_TIMEOUT:-180}"; fi
    return 0
}

_selftest() {
    declare -F invoke_preflight >/dev/null || { echo 'SelfTest FAIL preflight'; exit 1; }
    echo 'SelfTest PASS preflight'
}

if [[ "${BASH_SOURCE[0]}" == "${0}" ]]; then
    case "${1:-}" in --self-test) _selftest ;; esac
fi
