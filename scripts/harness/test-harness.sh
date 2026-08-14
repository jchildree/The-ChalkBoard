#!/usr/bin/env bash
set -uo pipefail

dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
fail=0

for f in "$dir"/lib/*.sh; do
    echo "== $(basename "$f") =="
    bash "$f" --self-test || fail=$((fail + 1))
done

source "$dir/config.sh"
for f in "$dir"/lib/*.sh; do source "$f"; done

for fn in kill_orphan_emulators reset_adb_server clear_locked_build_dir confirm_device get_failure_diagnosis invoke_preflight; do
    declare -F "$fn" >/dev/null || { echo "FAIL: $fn not defined"; fail=$((fail + 1)); }
done

if [[ $fail -gt 0 ]]; then echo "HARNESS SELFTEST: $fail failure(s)"; exit 1; fi
echo 'HARNESS SELFTEST: ALL PASS'
