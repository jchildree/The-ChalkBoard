#!/usr/bin/env bash
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/var/backups/chalkboard}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
RCLONE_REMOTE="${RCLONE_REMOTE:-}"
COMPOSE="${COMPOSE:-docker compose}"
DB_USER="${POSTGRES_USER:-chalkboard}"
DB_NAME="${POSTGRES_DB:-chalkboard}"
MIN_BYTES="${MIN_BYTES:-1024}"

ts="$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p "$BACKUP_DIR"
out="$BACKUP_DIR/chalkboard-$ts.dump.gz"

$COMPOSE exec -T db pg_dump -U "$DB_USER" -d "$DB_NAME" -Fc | gzip > "$out"

size="$(wc -c < "$out")"
if [ "$size" -lt "$MIN_BYTES" ]; then
  echo "backup too small ($size bytes), aborting: $out" >&2
  rm -f "$out"
  exit 1
fi

if [ -n "$RCLONE_REMOTE" ]; then
  rclone copy "$out" "$RCLONE_REMOTE"
  rclone delete "$RCLONE_REMOTE" --include 'chalkboard-*.dump.gz' --min-age "${RETENTION_DAYS}d"
fi

find "$BACKUP_DIR" -name 'chalkboard-*.dump.gz' -mtime "+$RETENTION_DAYS" -delete

echo "backup ok: $out ($size bytes)"
