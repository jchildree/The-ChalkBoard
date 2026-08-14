invoke_retry_delete() {
    local action="$1" max="${2:-3}" backoff="${3:-0}" i
    for ((i = 1; i <= max; i++)); do
        if eval "$action"; then return 0; fi
        [[ $i -lt $max ]] && sleep "$backoff"
    done
    return 1
}

clear_locked_build_dir() {
    local gradlew="$1"; shift
    [[ -n "$gradlew" && -x "$gradlew" ]] && "$gradlew" --stop >/dev/null 2>&1 || true
    local ok=0 d
    for d in "$@"; do
        [[ -d "$d" ]] || continue
        invoke_retry_delete "rm -rf '$d'" 3 1 || { echo "[clear-lock] could not delete $d"; ok=1; }
    done
    return $ok
}

_selftest() {
    _CALLS=0
    _attempt() { _CALLS=$((_CALLS + 1)); [[ $_CALLS -ge 2 ]]; }
    invoke_retry_delete '_attempt' 3 0 || { echo 'SelfTest FAIL clear-locked-build-dir'; exit 1; }
    [[ $_CALLS -eq 2 ]] || { echo "SelfTest FAIL clear-locked-build-dir calls=$_CALLS"; exit 1; }
    _CALLS=0
    _fail_always() { _CALLS=$((_CALLS + 1)); return 1; }
    invoke_retry_delete '_fail_always' 3 0 && { echo 'SelfTest FAIL clear-locked-build-dir'; exit 1; }
    [[ $_CALLS -eq 3 ]] || { echo "SelfTest FAIL clear-locked-build-dir cap=$_CALLS"; exit 1; }
    echo 'SelfTest PASS clear-locked-build-dir'
}

if [[ "${BASH_SOURCE[0]}" == "${0}" ]]; then
    case "${1:-}" in --self-test) _selftest ;; esac
fi
