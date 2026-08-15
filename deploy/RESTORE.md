# Backup and restore

## Nightly backup

`scripts/backup/pg_backup.sh` dumps the `db` service with `pg_dump -Fc`, gzips
to `$BACKUP_DIR`, ships off-box when `$RCLONE_REMOTE` is set, and prunes local
dumps older than `$RETENTION_DAYS`.

Schedule via host cron (runs on the VPS, not inside a container):

```cron
15 3 * * * cd /srv/chalkboard && BACKUP_DIR=/var/backups/chalkboard RCLONE_REMOTE=b2:chalkboard-backups scripts/backup/pg_backup.sh >> /var/log/chalkboard-backup.log 2>&1
```

Env: `BACKUP_DIR`, `RETENTION_DAYS` (default 14), `RCLONE_REMOTE` (empty = local
only), `POSTGRES_USER`, `POSTGRES_DB`. The script aborts if the dump is under
`MIN_BYTES` (default 1024) so a failed dump never overwrites a good rotation.

## Restore into a scratch database (verify a backup)

```bash
gunzip -c chalkboard-<ts>.dump.gz > /tmp/chalkboard.dump
docker compose exec -T db createdb -U chalkboard chalkboard_scratch
docker compose exec -T db pg_restore -U chalkboard -d chalkboard_scratch < /tmp/chalkboard.dump
docker compose exec -T db psql -U chalkboard -d chalkboard_scratch -c "SELECT count(*) FROM households;"
```

Compare row counts against production to confirm the dump is complete.

## Restore into production (disaster recovery)

1. Stop the API: `docker compose stop api`.
2. Drop and recreate the database, or restore into a fresh volume.
3. `pg_restore -U chalkboard -d chalkboard --clean --if-exists < dump`.
4. Start the API: `docker compose start api`; check `/healthz`.

## Migrations note

The API applies migrations on startup (see `internal/db/Migrate`), tracked in
`schema_migrations`, and is the sole migration authority. `initdb` no longer
mounts the migrations, so a fresh database gets every migration in order and an
existing one gets only the pending ones. Restarting the API after adding a
migration applies it.
