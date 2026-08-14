#!/usr/bin/env bash
set -uo pipefail

dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$dir/config.sh"
for f in "$dir"/lib/*.sh; do source "$f"; done

task="${1:-:app:assembleDebug}"
max="$HARNESS_MAX_RETRIES"

write_log() {
    [[ -f "$HARNESS_CHECKPOINT_JS" ]] || return 0
    command -v node >/dev/null 2>&1 || return 0
    node "$HARNESS_CHECKPOINT_JS" "$HARNESS_STATE_FILE" harness-build "$1" "$2" >/dev/null 2>&1 || true
}

if [[ ! -x "$HARNESS_GRADLEW" ]]; then
    echo "[build] gradlew not found/executable at $HARNESS_GRADLEW; tool absent, exit clean"
    exit 0
fi

needs_device=0
[[ "$task" == *install* || "$task" == *connected* ]] && needs_device=1

for ((attempt = 0; attempt <= max; attempt++)); do
    echo "[build] attempt $attempt : preflight"
    invoke_preflight "$needs_device"
    write_log "preflight" "$attempt"

    echo "[build] gradle $task"
    log="$(cd "$HARNESS_ANDROID_DIR" && "$HARNESS_GRADLEW" "$task" 2>&1)"; code=$?
    echo "$log"

    if [[ $code -eq 0 ]]; then
        echo '[build] SUCCESS'
        write_log "done" "$attempt"
        [[ -f "$HARNESS_STATE_FILE" ]] && rm -f "$HARNESS_STATE_FILE"
        exit 0
    fi

    read -r cls rec <<<"$(get_failure_diagnosis "$log")"
    echo "[build] FAILED class=$cls recovery=$rec"
    write_log "fail-$cls-$rec" "$attempt"

    if [[ "$cls" == "code" ]]; then
        echo '[build] code failure -- not retrying'
        exit 1
    fi
    if [[ $attempt -ge $max ]]; then
        echo '[build] retries exhausted'
        exit 1
    fi

    case "$rec" in
        clear-locked-build-dir) clear_locked_build_dir "$HARNESS_GRADLEW" "${HARNESS_BUILD_DIRS[@]}" ;;
        confirm-device)         kill_orphan_emulators; confirm_device "$HARNESS_BOOT_TIMEOUT" ;;
        reset-adb-server)       reset_adb_server "$HARNESS_ADB_PORT" ;;
        *)                      invoke_preflight "$needs_device" ;;
    esac
done

exit 1
