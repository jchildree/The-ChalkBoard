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
   LAN address (for example 192.168.1.50).
2. Add port forwards to that address: TCP 80 -> 80 and TCP 443 -> 443.
   Do not forward SSH or anything else.
3. In Hostinger DNS for `<your-domain>`, add an A record: name `api`, value
   your public IP. Wait until `nslookup api.<your-domain>` shows it.
4. Your public IP can change when the router restarts or the ISP renews the
   lease. Ask the ISP about a static IP, or update the A record when it
   changes. If the app suddenly cannot connect, check this first.
5. Home Wi-Fi gotcha: many routers cannot loop a request for their own public
   address back inside (NAT loopback). If the app works on mobile data but not
   on your home Wi-Fi, that is why. Test on mobile data.

## 3. Code and config on the Pi

```bash
git clone https://github.com/jchildree/The-ChalkBoard.git && cd The-ChalkBoard
```

Create `.env` in the repo root (never commit it):

```text
POSTGRES_PASSWORD=<long random>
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
pause while Caddy gets its certificate. Redeploy after a pull with the same
command.

## 5. Backups (do not skip)

A dead SSD with no copy loses everything. Dump nightly and copy off the Pi:

```bash
sudo apt install -y rclone && rclone config   # add a remote, e.g. Backblaze B2 or Google Drive
( crontab -l 2>/dev/null; echo "17 3 * * * cd $HOME/The-ChalkBoard && RCLONE_REMOTE=<remote>:chalkboard COMPOSE='docker compose -f docker-compose.yml -f docker-compose.prod.yml' ./scripts/backup/pg_backup.sh" ) | crontab -
```

`deploy/RESTORE.md` covers restoring. Test a restore once before relying on it.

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
