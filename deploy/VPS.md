# Deploying to a VPS

Target: one Ubuntu 22.04/24.04 VPS running Docker Compose, with Caddy serving
https for `api.<your-domain>`. Assumes the DNS name points at the VPS.

## 1. DNS

Add an A record: `api` -> the VPS public IPv4 address. Wait until
`nslookup api.<your-domain>` returns that address. Caddy needs this before it
can get a certificate.

## 2. Server hardening (once)

```bash
adduser deploy && usermod -aG sudo deploy
# copy your SSH key to the deploy user, then disable root and password login
ufw allow OpenSSH && ufw allow 80 && ufw allow 443 && ufw enable
```

Open only 22, 80 and 443. Postgres and the API port must stay closed.

## 3. Docker and the code

```bash
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker deploy
git clone https://github.com/jchildree/The-ChalkBoard.git && cd The-ChalkBoard
```

## 4. Configuration

Create `.env` in the repo root (never commit it):

```text
POSTGRES_PASSWORD=<long random>
CHALKBOARD_DOMAIN=api.<your-domain>
ANTHROPIC_API_KEY=<optional, enables Chalky and receipt scan>
```

Optional Google Calendar: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`,
`GOOGLE_REDIRECT_URL`, `GOOGLE_TOKEN_KEY`.

## 5. Start

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
curl -fsS https://api.<your-domain>/healthz
```

Migrations run when the API starts. Redeploy after a pull with the same
command.

## 6. Backups

`scripts/backup/pg_backup.sh` dumps Postgres to `BACKUP_DIR`. Run it daily:

```bash
( crontab -l 2>/dev/null; echo "17 3 * * * cd $HOME/The-ChalkBoard && COMPOSE='docker compose -f docker-compose.yml -f docker-compose.prod.yml' ./scripts/backup/pg_backup.sh" ) | crontab -
```

Copy dumps off the server (set `RCLONE_REMOTE`). `deploy/RESTORE.md` covers
restoring. Test a restore once before relying on it.
