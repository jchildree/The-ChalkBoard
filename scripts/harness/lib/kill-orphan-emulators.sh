is_orphan_name() {
    local name="$1"; shift
    local p
    for p in "$@"; do [[ "$name" == *"$p"* ]] && return 0; done
    return 1
}

kill_orphan_emulators() {
    local patterns=(qemu-system emulator crashpad_handler)
    command -v pgrep >/dev/null 2>&1 || { echo '[kill-orphans] pgrep not found; skip'; return 0; }
    local killed=0 p pid
    for p in "${patterns[@]}"; do
        for pid in $(pgrep -f "$p" 2>/dev/null || true); do
            kill -9 "$pid" 2>/dev/null && killed=$((killed + 1)) || true
        done
    done
    echo "[kill-orphans] killed $killed process(es)"
}

_selftest() {
    is_orphan_name qemu-system-x86_64 qemu-system emulator crashpad_handler || { echo 'SelfTest FAIL kill-orphan-emulators'; exit 1; }
    is_orphan_name crashpad_handler qemu-system emulator crashpad_handler || { echo 'SelfTest FAIL kill-orphan-emulators'; exit 1; }
    is_orphan_name notepad qemu-system emulator crashpad_handler && { echo 'SelfTest FAIL kill-orphan-emulators'; exit 1; }
    echo 'SelfTest PASS kill-orphan-emulators'
}

if [[ "${BASH_SOURCE[0]}" == "${0}" ]]; then
    case "${1:-}" in --self-test) _selftest ;; esac
fi
