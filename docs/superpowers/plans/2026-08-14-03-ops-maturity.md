# Plan 03: Ops maturity

**Wave:** 2 (depends on Plan 02)
**Consumes:** RLS-tested backend and migration set from Plan 02.
**Produces:** nightly off-box Postgres backup with restore doc; TLS reverse
proxy (Caddy) config; one-command VPS deploy.
**Owns exclusively:** `deploy/**`, `docker-compose*.yml`, `Caddyfile`,
`scripts/backup/**`.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Production the self-hosted stack: automated encrypted nightly backups off the
box, HTTPS termination, and a repeatable deploy. No app-code changes.

## Architecture / tech stack

Docker Compose (Postgres + Go API + Caddy) on a single VPS. Caddy auto-TLS via
Let's Encrypt. Backups via `pg_dump` in a cron container, shipped off-box.

## Steps

- [ ] Add `scripts/backup/pg_backup.sh`: `pg_dump` custom format, gzip,
  timestamped filename, upload to off-box target (rclone/S3 via env), prune
  older than N days. ASCII only.
- [ ] Add a `backup` service (or host cron) invoking `pg_backup.sh` nightly;
  document required env in `.env.example`.
- [ ] Write `deploy/RESTORE.md`: exact `pg_restore` procedure from a nightly
  artifact into a fresh Postgres.
- [ ] Harden `Caddyfile`: real domain, auto-HTTPS, reverse_proxy to the API,
  security headers.
- [ ] Add `deploy/deploy.sh`: pull, `docker compose up --build -d`, run pending
  migrations, health-check `/healthz`, roll back on non-200.
- [ ] Verify: bring the stack up locally, hit health, run a backup, restore into
  a scratch DB, confirm row counts match.

## Verify

```bash
docker compose up --build -d
curl -fsS http://localhost:8080/healthz
bash scripts/backup/pg_backup.sh   # produces an artifact
# restore into scratch db per deploy/RESTORE.md, compare row counts
```

## Self-review

- Backup runs unattended and lands off-box, not just on the same disk.
- Restore doc tested end-to-end, not assumed.
- Caddy serves HTTPS; HTTP redirects.
- Deploy is idempotent and health-gated with rollback.
