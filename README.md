
# The Chalkboard
<img width="1287" height="1222" alt="ChatGPT Image Jul 16, 2026, 09_12_43 PM" src="https://github.com/user-attachments/assets/640a0c05-8a4c-49f9-8401-d36025253112" />


**The Chalkboard** is an active family-organization app for keeping household life in one place. The project includes a native Android app, a Go/PostgreSQL API, a self-hosted Docker Compose deployment, and an iOS client effort.

> **Project status:** Android is the primary client and the backend has substantial feature implementations. The backend GitHub Actions workflow (format, vet, build, tests against Postgres) is the CI gate; check its [latest run on `main`](https://github.com/jchildree/The-ChalkBoard/actions/workflows/backend.yml) for current status. That workflow checks the backend only; it does not validate Android or iOS. The iOS client has **not yet been verified with a macOS/Xcode build**.

## What it does

The app is designed to help a household coordinate everyday life, with features including:

- A family home dashboard, calendar, tasks, and projects
- Cookbook, meal planning, recipes, and shopping lists
- A shared inbox and household requests
- Health tracking and household settings
- Offline-capable Android data and synchronization

Feature coverage and platform readiness can differ. See the relevant source, tests, and current plans before treating an individual feature as complete on every client.

## Project components

| Directory | Description | Technology |
| --- | --- | --- |
| [`android/`](android/) | Primary client | Kotlin, Jetpack Compose, Room, Retrofit, DataStore, WorkManager |
| [`backend/`](backend/) | API, data access, and database migrations | Go, chi, pgx, PostgreSQL |
| [`ios/`](ios/) | Client intended to mirror Android | SwiftUI, GRDB; requires macOS and Xcode |
| [`deploy/`](deploy/) | Self-hosted deployment and operations configuration | Docker Compose, Caddy |
| [`docs/superpowers/plans/`](docs/superpowers/plans/) | Implementation plans and progress records | Markdown |
| [`docs/superpowers/adrs/`](docs/superpowers/adrs/) | Accepted architecture decisions | Markdown |
| [`Family App Documentation Review/`](Family%20App%20Documentation%20Review/) | Original prototype and design references | HTML and planning documents |

The prototype design reference is [`The Chalkboard v2.dc.html`](Family%20App%20Documentation%20Review/The%20Chalkboard%20v2.dc.html). Planning documents describe intent and progress; verify current implementation in code and tests.

## Run the local backend stack

### Requirements

- Docker with the Compose plugin
- Git

### Start

From the repository root:

```sh
cp .env.example .env
docker compose up --build
```

The Compose stack starts PostgreSQL, the API, and Caddy. The development override publishes the API on port `8080`; Caddy publishes ports `80` and `443`.

- API health: <http://localhost:8080/healthz>
- API readiness: <http://localhost:8080/readyz>
- Through Caddy: <http://localhost/healthz>

Stop the stack with `Ctrl+C`, or run `docker compose down`. Database data is kept in a named volume; remove it only if you intend to delete local data.

The root `.env.example` contains local development defaults. Change credentials and configure the domain and any integrations before using a deployment beyond local development. Optional backend integrations (such as Google Calendar and Chalky) are configured through backend environment variables; see [`backend/.env.example`](backend/.env.example). Keep secrets out of source control.

## Build and test

### Backend

The backend CI workflow runs formatting validation, `go vet`, build, and the full Go test suite against PostgreSQL 16. With Go installed, run from `backend/`:

```sh
gofmt -l .
go vet ./...
go build ./...
go test ./...
```

Integration tests may require a running PostgreSQL database and `TEST_DATABASE_URL`. The workflow definition in [`.github/workflows/backend.yml`](.github/workflows/backend.yml) is the authoritative reference for CI setup and checks.

### Android

Open the `android/` directory in Android Studio and let it sync the Gradle project. The Android app targets Java 17 and Android API 26 or newer. Build and run it using Android Studio and an emulator or device. The client uses the Go API; use the local stack above for backend-dependent development.

### iOS

The iOS client is an **unverified development effort**. Building and testing requires macOS and Xcode. Follow [`ios/README.md`](ios/README.md) for its current project-generation and build instructions, and treat successful compilation/testing as unconfirmed until performed on a Mac.

## Architecture notes

- Android is the primary client; preserve its native Kotlin/Compose/Room architecture.
- iOS and Android use the same Go API contracts. Check the Android DTOs and backend handlers together when changing API fields.
- Household data must remain isolated. Follow the backend's household-context and row-level security patterns.
- Offline synchronization is implemented on Android. Review its local entities, pending mutations, merge behavior, and server sync endpoints before changing sync semantics.
- Read relevant [ADRs](docs/superpowers/adrs/) before changing established architectural behavior.

## Contributing

Before making changes, review [`CLAUDE.md`](CLAUDE.md) for repository-specific architecture, documentation, and editing guidance. Check the current implementation plans in [`docs/superpowers/plans/`](docs/superpowers/plans/) and verify their status against source and tests; some older component READMEs and planning records may be stale.

For backend changes, run the checks above. For client changes, run the relevant platform build and tests when the required toolchain is available, and state clearly when a platform could not be verified.

## License

No license is specified in this repository yet. Unless a license is added, do not assume the code is available for reuse under an open-source license.
