# Chalkboard API

Go API for The Chalkboard: chi router, pgx pool, and Postgres with household-scoped data and row-level security.
Check source and tests for the state of an individual feature.

## Layout

- `cmd/api/` -- API entrypoint (config load, pgx pool, graceful shutdown)
- `cmd/import-cooklang/` -- recipe import tool
- `internal/httpapi/` -- chi router and HTTP handlers
- `internal/` -- one package per area, each with its own store: `auth`, `syncengine`, `recipes`, `mealplan`, `shopping`, `shoplist`, `inbox`, `health`, `healthlogs`, `projects`, `requests`, `prefs`,
  `pricing`, `entitlement`, `google`, `chalky`, `config` and `db`
- `db/migrations/` -- SQL migrations, applied by Postgres on first boot of a fresh volume
- `sqlc.yaml` -- sqlc config; there are no sqlc queries today and stores use pgx directly

Follow the existing household-context and transaction patterns when adding a store, and keep new tables under row-level
security.

## Run the stack

From the repo root:

```bash
cp .env.example .env
docker compose up --build
```

- API: `http://localhost:8080/healthz` and `/readyz`
- Through Caddy: `http://localhost/healthz`

Production and Raspberry Pi deployment use the compose overlays and runbooks (`deploy/VPS.md`, `deploy/PI.md`,
`deploy/RESTORE.md`) and the root `docker-compose.*.yml` files.

## Test and build

The CI workflow (`.github/workflows/backend.yml`) runs gofmt, `go vet ./...`, `go build ./...` and
`go test -count=1 ./...` against a throwaway Postgres 16. Integration tests need a database:

```bash
export TEST_DATABASE_URL="postgres://chalkboard:chalkboard@localhost:5432/chalkboard_test?sslmode=disable"
cd backend && go test -count=1 ./...
```

Without Go installed locally:

```bash
docker run --rm -v "$PWD/backend":/src -w /src golang:1.23-alpine \
  sh -c "go vet ./... && go build ./... && go test ./..."
```

Check the output: a run that skipped integration tests because no database was reachable does not count as passing.
