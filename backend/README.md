# Chalkboard API

Go API skeleton for the Chalkboard backend: chi router, pgx pool, Postgres with
one-household-per-row row-level security. M1 foundation.

## Layout

- `cmd/api/` -- entrypoint (config load, pgx pool, graceful shutdown)
- `internal/config/` -- env-driven config
- `internal/httpapi/` -- chi router and handlers (`/healthz`, `/readyz`)
- `db/migrations/` -- SQL migrations, applied by Postgres on first boot
- `db/queries/` -- sqlc query sources (empty until first feature)
- `sqlc.yaml` -- sqlc codegen config (`internal/dbgen`)

## Run the stack

From the repo root:

```bash
cp .env.example .env
docker compose up --build
```

- API: `http://localhost:8080/healthz` and `/readyz`
- Through Caddy: `http://localhost/healthz`

## Test and build (no local Go required)

```bash
docker run --rm -v "$PWD/backend":/src -w /src golang:1.23-alpine \
  sh -c "go mod tidy && go vet ./... && go build ./... && go test ./..."
```

`go mod tidy` generates `go.sum` on first run.

## Regenerate sqlc

```bash
docker run --rm -v "$PWD/backend":/src -w /src sqlc/sqlc generate
```
