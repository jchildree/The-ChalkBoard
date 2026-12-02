# Running on a Raspberry Pi (Pi 4, 4 GB) with port forwarding

Caddy gets an https certificate from Let's Encrypt and serves
`api.<your-domain>` straight from your home connection. This needs a real
public IP address (your router's WAN address must match "what is my IP").
If you would rather not open ports, see "Alternative: Cloudflare Tunnel" below.

## 1. Hardware and OS

- Boot and store data on a USB 3 SSD, not an SD card (databases wear SD cards
  out). Use a decent 5V/3A power supply. A small UPS is worth it.
- Flash Raspberry Pi OS Lite (64-bit) with Raspberry Pi Imager. In the
  advanced options set a hostname, create a user, enable SSH with your public
  key, and turn off password login.
- Update, then install Docker:

```bash
sudo apt update && sudo apt full-upgrade -y
sudo apt install -y git
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker $USER   # log out and back in
```

- Firewall: allow only SSH, web and TLS.

```bash
sudo apt install -y ufw
sudo ufw allow OpenSSH && sudo ufw allow 80/tcp && sudo ufw allow 443/tcp
sudo ufw enable
```

## 2. Network

1. In the router, add a DHCP reservation so the Pi always gets the same
   LAN address (for example 192.168.1.50). Use the Ethernet address; if Wi-Fi
   is also connected, turn it off with `sudo nmcli radio wifi off`.
2. Forward TCP 443 -> 443 to that address, and TCP 80 -> 80 if it is free.
   Port 443 alone is enough for the certificate, so leave port 80 alone if
   something else already uses it. Do not forward SSH or anything else.
3. In Hostinger DNS for `<your-domain>`, add an A record: name `api`, value
   your **public** IP (what a "what is my IP" site shows), not the Pi's
   `192.168.x.x` address. A short TTL such as 300 makes mistakes cheap.
4. Check the name with [Let's Debug](https://letsdebug.net) (TLS-ALPN-01)
   before starting the server. Let's Encrypt allows only 5 failed attempts per
   hour, so fix DNS first instead of restarting Caddy repeatedly.
5. Your public IP can change when the router restarts or the ISP renews the
   lease. Ask the ISP about a static IP, or update the A record when it
   changes. If the app suddenly cannot connect, check this first.
6. Home Wi-Fi gotchas: some routers cannot loop a request for their own public
   address back inside, and some rewrite DNS answers so the name resolves to
   the Pi's LAN address at home. Test on mobile data to see what the outside
   world sees.

## 3. Code and config on the Pi

The repository is private, so give the Pi a read-only deploy key:

```bash
ssh-keygen -t ed25519 -N "" -f ~/.ssh/id_ed25519
cat ~/.ssh/id_ed25519.pub
```

Add that one line on GitHub under the repository's Settings, Deploy keys,
without write access. Then:

```bash
git clone git@github.com:jchildree/The-ChalkBoard.git && cd The-ChalkBoard
```

Create `.env` in the repo root (never commit it):

```text
POSTGRES_PASSWORD=<output of: openssl rand -hex 24>
CHALKBOARD_DOMAIN=api.<your-domain>
ANTHROPIC_API_KEY=<optional, enables Chalky and receipt scan>
PRIVACY_EMAIL=<public address shown on the privacy policy>
# Mailbox that sends password reset codes. Use port 587 (STARTTLS), not 465.
SMTP_HOST=<for Hostinger mail: smtp.hostinger.com>
SMTP_PORT=587
SMTP_USER=<full mailbox address, shown as the sender>
SMTP_PASSWORD=<mailbox password>
```

## 4. Start

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
curl -fsS https://api.<your-domain>/healthz
```

The first build on a Pi takes several minutes, and the first https request may
pause while Caddy gets its certificate. To update the server later:

```bash
cd ~/The-ChalkBoard && git pull && docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

If a change needs a new app version too, check the pull request for the order.

### Moving an existing database to the Pi

Skip this for a fresh install. Stop the old API first so nothing changes after
the dump, then on the old machine:

```bash
docker compose exec -T db pg_dump -U chalkboard -d chalkboard -Fc -f /tmp/chalkboard.dump
docker compose cp db:/tmp/chalkboard.dump .
scp chalkboard.dump <user>@<pi-address>:
```

On the Pi, after the first start. This **replaces** the Pi's database:

```bash
cd ~/The-ChalkBoard
C="docker compose -f docker-compose.yml -f docker-compose.prod.yml"
$C stop api
$C exec -T db dropdb -U chalkboard --force chalkboard
$C exec -T db createdb -U chalkboard chalkboard
$C exec -T db pg_restore -U chalkboard -d chalkboard --exit-on-error < ~/chalkboard.dump
$C start api
```

Delete the dump files afterwards; they hold all household data.

## 5. Backups (do not skip)

A dead disk with no copy loses everything. Dump nightly and copy off the Pi.
Backblaze B2 works well: create a private bucket with default encryption, set
its lifecycle to "Keep only the last version", and add an application key
limited to that bucket with read and write access.

```bash
sudo apt install -y rclone && rclone config   # new remote "b2", type b2, paste keyID and applicationKey
cd ~/The-ChalkBoard
BUCKET=<your-bucket>
BACKUP_DIR=$HOME/backups RCLONE_REMOTE=b2:$BUCKET COMPOSE='docker compose -f docker-compose.yml -f docker-compose.prod.yml' ./scripts/backup/pg_backup.sh
rclone ls b2:$BUCKET
```

Once that works, schedule it (run this only once):

```bash
( crontab -l 2>/dev/null; echo "17 3 * * * cd $HOME/The-ChalkBoard && BACKUP_DIR=$HOME/backups RCLONE_REMOTE=b2:$BUCKET COMPOSE='docker compose -f docker-compose.yml -f docker-compose.prod.yml' ./scripts/backup/pg_backup.sh >> $HOME/backup.log 2>&1" ) | crontab -
```

`BACKUP_DIR` is required: the script's default folder needs root. Nothing alerts
you when a backup fails, so read `~/backup.log` now and then.

Google Drive also works, but rclone's shared Google client ID is being retired,
so you would need to create your own.

Test a restore from the off-site copy before relying on it, using a scratch
database so the real one is untouched:

```bash
C="docker compose -f docker-compose.yml -f docker-compose.prod.yml"
rclone copy b2:$BUCKET/<file>.dump.gz /tmp/restoretest/
$C exec -T db createdb -U chalkboard chalkboard_scratch
gunzip -c /tmp/restoretest/<file>.dump.gz | $C exec -T db pg_restore -U chalkboard -d chalkboard_scratch --exit-on-error
$C exec -T db psql -U chalkboard -d chalkboard_scratch -Atc "SELECT count(*) FROM households"
$C exec -T db dropdb -U chalkboard chalkboard_scratch
rm -r /tmp/restoretest
```

`deploy/RESTORE.md` covers restoring into production.

## 6. Chalkboard Plus purchases

The server grants Plus only after Google Play confirms a subscription. Without
the key below, buying fails safely and nobody gets Plus.

1. Play Console, Monetize, Subscriptions: create a subscription with product ID
   `plus` and at least one base plan (monthly, yearly or both). Activate it.
2. Google Cloud Console: create a project, enable the **Google Play Android
   Developer API**, create a service account and download its JSON key.
3. Play Console, Users and permissions: invite the service account's email with
   "View financial data" and "Manage orders and subscriptions".
4. On the Pi, put the key into `.env` as one line and restart the API:

```bash
echo "GOOGLE_PLAY_KEY_BASE64=$(base64 -w0 ~/play-key.json)" >> ~/The-ChalkBoard/.env
rm ~/play-key.json
cd ~/The-ChalkBoard && docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d
```

5. Play Console, Setup, License testing: add tester Gmail addresses. They can
   subscribe without being charged. Check the API log for "google play purchase
   checks enabled".

Access can lag Google by a few minutes after step 3.

## Limits

The Pi is a single machine on one home connection. A power cut or ISP outage
takes the API offline until it returns; phones keep working offline and sync
later. If real traffic outgrows it, the same containers and a database dump
move to any VPS (see `deploy/VPS.md`).

## Alternative: Cloudflare Tunnel (no open ports)

Needs the domain's DNS on Cloudflare (use a second cheap domain to leave your
main one alone). Skip the port forwards and the A record, then:

1. In Cloudflare Zero Trust create a tunnel, copy its token, and add a public
   hostname `api.<domain>` with service HTTP `caddy:80`.
2. Add `CLOUDFLARE_TUNNEL_TOKEN=<token>` to `.env`.
3. Start with the tunnel overlay, which removes Caddy's public ports and reads
   the client IP from Cloudflare so the login rate limit keeps working:

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml -f docker-compose.tunnel.yml up -d --build
```
