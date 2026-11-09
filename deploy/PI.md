# Running on a Raspberry Pi (Pi 4, 4 GB) behind a Cloudflare Tunnel

No router ports are opened. A `cloudflared` container dials out to Cloudflare,
which serves https for `api.<your-domain>` and forwards requests to Caddy and
the API on the Pi.

## 1. Hardware and OS

- Boot and store data on a USB 3 SSD, not an SD card (databases wear SD cards
  out). Use a decent 5V/3A power supply. A small UPS is worth it.
- Flash Raspberry Pi OS Lite (64-bit) with Raspberry Pi Imager. In the
  advanced options set a hostname, create a user, enable SSH with your public
  key, and turn off password login.
- Update, then install Docker:

```bash
sudo apt update && sudo apt full-upgrade -y
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker $USER   # log out and back in
```

- Give the Pi a fixed address on your network (a DHCP reservation in the router).

## 2. Move DNS to Cloudflare

Do this carefully: your website and email depend on these records.

1. Create a free Cloudflare account and choose Add a site: `<your-domain>`.
2. Cloudflare imports the existing records. Compare them with the current DNS
   list in Hostinger one by one. Add anything missing, especially `MX`, `TXT`
   (SPF, DKIM, DMARC) and the website's `A` or `CNAME` records.
3. Set mail records and anything non-web to DNS only (grey cloud).
4. At the domain registrar, replace the nameservers with the two Cloudflare
   gives you. Propagation takes minutes to a day.
5. Confirm the website and email still work before continuing.

If the domain is registered at Hostinger, the nameserver setting is in the
domain's DNS / Nameservers page.

## 3. Create the tunnel

1. In Cloudflare open Zero Trust, then Networks, then Tunnels, then Create a
   tunnel (Cloudflared).
2. Name it `chalkboard`. Copy the tunnel token from the install command.
3. Add a public hostname: subdomain `api`, domain `<your-domain>`, service
   type HTTP, URL `caddy:80`.

## 4. Code and config on the Pi

```bash
git clone https://github.com/jchildree/The-ChalkBoard.git && cd The-ChalkBoard
```

Create `.env` in the repo root (never commit it):

```text
POSTGRES_PASSWORD=<long random>
CHALKBOARD_DOMAIN=api.<your-domain>
CLOUDFLARE_TUNNEL_TOKEN=<token from step 3>
ANTHROPIC_API_KEY=<optional, enables Chalky and receipt scan>
```

## 5. Start

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml -f docker-compose.tunnel.yml up -d --build
curl -fsS https://api.<your-domain>/healthz
```

The first build on a Pi takes several minutes. Redeploy after a pull with the
same command.

## 6. Backups (do not skip)

A dead SSD with no copy loses everything. Dump nightly and copy off the Pi:

```bash
sudo apt install -y rclone && rclone config   # add a remote, e.g. Backblaze B2 or Google Drive
( crontab -l 2>/dev/null; echo "17 3 * * * cd $HOME/The-ChalkBoard && RCLONE_REMOTE=<remote>:chalkboard COMPOSE='docker compose -f docker-compose.yml -f docker-compose.prod.yml -f docker-compose.tunnel.yml' ./scripts/backup/pg_backup.sh" ) | crontab -
```

`deploy/RESTORE.md` covers restoring. Test a restore once before relying on it.

## Limits

The Pi is a single machine on one home connection. A power cut or ISP outage
takes the API offline until it returns; phones keep working offline and sync
later. If real traffic outgrows it, the same containers and a database dump
move to any VPS (see `deploy/VPS.md`).
