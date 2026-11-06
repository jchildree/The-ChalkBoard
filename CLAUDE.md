# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

The Chalkboard is an active family-organization app build, not a planning-only repository. The native Android app and Go/Postgres backend contain substantial feature implementations; an iOS client has also been scaffolded, but has not yet been verified with Xcode.

The repository is private and uses `main` as its default branch. The latest backend GitHub Actions run on `main` passed on 2026-11-06. That workflow verifies Go formatting, vet, build, and the Postgres-backed backend test suite. It does not verify Android or iOS builds.

## Project layout

- `android/` -- primary Android client: Kotlin, Jetpack Compose, Room, Retrofit, DataStore, and WorkManager. The app includes auth, home, calendar/tasks, cookbook and meal planning, shopping, inbox, projects, health, settings, and Chalky assistant features. It has a design theme, bundled Nunito and Caveat fonts, recipe seed data, offline mutation queues, and sync/merge logic. See `android/README.md` and the implementation before assuming a feature is complete.
- `backend/` -- Go API using chi and pgx, with Postgres migrations, household-scoped data access/RLS, auth, sync, and feature handlers/stores. Migrations are under `backend/db/migrations/`; integration tests require Postgres. See `backend/README.md`.
- `ios/` -- SwiftUI client scaffold intended to mirror Android against the same API. It requires macOS and Xcode; its README explicitly marks the code unverified. Do not claim it builds until it has been built and tested on a Mac.
- `deploy/`, `docker-compose.yml`, `docker-compose.override.yml` -- local stack and deployment/restore configuration. Review the current scripts and docs before making operational claims.
- `Family App Documentation Review/` -- original interactive prototype and planning documents. `The Chalkboard v2.dc.html` remains the visual reference; the SDLC Overview and Plan are architectural/planning references, not a substitute for checking implemented code.
- `docs/superpowers/plans/` -- implementation plans and orchestration status for backend, Android, operations, and iOS work. These are useful progress records but can lag code; verify status in source and tests.
- `docs/superpowers/adrs/` -- accepted architecture decisions.
- `docs/agents/` -- repository conventions for local issue tracking, triage labels, and domain documentation.
- `.claude/` -- installed Claude Code skills, agents, and hooks. `Claud-itect-Skill-main/` is the corresponding skill-pack source copy. Keep source and installed copies aligned when intentionally changing the skill pack; do not casually edit generated or duplicated files.

## Architecture and implementation guidance

- Android is the primary client. Preserve native Kotlin/Compose/Room architecture; do not replace it with Flutter.
- iOS is a SwiftUI/GRDB port and uses the same Go API contracts. Android DTOs and backend handlers are the current contract references; verify both sides when changing API fields.
- The backend is a single Go API with Postgres. Maintain household isolation and row-level security for household data. Follow existing transaction and household-context patterns in handlers and stores.
- Offline operation is an implemented concern, not merely a future plan. Check the relevant Room entities, pending-mutation queues, sync repositories/workers, merge policies, and server sync endpoints before modifying data flows.
- The self-hosted deployment target uses Docker Compose and Caddy. Review `deploy/`, compose configuration, and restore documentation before changing deployment behavior.
- The prototype's purple palette, Nunito and Caveat typography, and 44dp minimum touch target guide Android styling. Keep shared components and existing theme tokens consistent.

## Editing the planning documents

Current design documents are omelette Design Components (`.dc.html`) rendered by `support.js`:

- Edit the `.dc.html` source files, including their template markup and inline `<style>`.
- Never edit `support.js`; it is generated from `dc-runtime/src/*.ts` and provides the React-backed `<x-dc>` runtime.
- Never edit `deck-stage.js`, `doc-page.js`, or `image-slot.js`; they are copied omelette starters and can be overwritten by `copy_starter_component`. Their header usage comments are the authoring reference.
- Treat exported PDFs, PPTX files, screenshots, uploads, and thumbnails as generated artifacts unless a task explicitly says otherwise.

Template model:

- `<helmet>` contains head content such as fonts and base styles.
- `sc-if value="{{ expr }}"` creates conditional blocks.
- `{{ binding }}` interpolates values; `onClick="{{ handler }}"` binds events.
- `<x-import ... from="./deck-stage.js">` embeds a slide deck; slides are inline-styled `<section>` elements.

The runtime is rebuilt upstream with `cd dc-runtime && bun run build`, not from this repository.

## Build and test

Run builds and tests for every affected component. Verify actual tool output, including integration-test dependencies; do not count a command as passing if it exited early due to Docker, SDK, emulator, or connectivity problems.

### Android

The Gradle wrapper is committed under `android/gradlew` and `android/gradlew.bat`. With JDK 17 and a configured Android SDK, run from `android/`:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

A local Android SDK path belongs in the ignored `android/local.properties`; do not commit machine-specific paths. See `android/README.md` for Android Studio setup and module details.

### Backend

See `backend/README.md` for the Docker Compose stack and local build/test commands. The backend CI workflow is `.github/workflows/backend.yml`; it runs `gofmt` validation, `go vet ./...`, `go build ./...`, and `go test -count=1 ./...` against a throwaway Postgres 16 service. Run the full suite when changing backend code or migrations, and ensure the database-backed integration tests actually ran.

### iOS

Build and test on macOS with Xcode. Follow `ios/README.md` to install/use XcodeGen, generate `Chalkboard.xcodeproj`, and run the `Chalkboard` scheme. The repository's iOS status is unverified until this process has been completed; Windows-only checks are not a substitute.

### Local stack

The root compose setup starts the development services. Use `.env.example` and the repository's deployment/backend documentation to configure it. Do not commit populated secrets or local `.env` files.

## Planning, issue tracking, and domain docs

- Feature issues and PRDs use local Markdown under `.scratch/<feature-slug>/`; follow `docs/agents/issue-tracker.md`. This is a local convention, not a GitHub issue tracker.
- The canonical triage role strings are `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, and `wontfix`; see `docs/agents/triage-labels.md`.
- Domain documentation uses a root `CONTEXT.md` and `docs/adr/` when needed. See `docs/agents/domain.md` and existing accepted decisions under `docs/superpowers/adrs/` before adding or changing architectural guidance.
- Check the relevant plan and orchestration status under `docs/superpowers/plans/`, but reconcile it with the current source, tests, and CI before relying on its completion label.

## Character constraints

Never use non-ASCII characters in source files or documentation. A pre-commit hook blocks them. Use ASCII equivalents such as `-` and `->`.

## Git and push workflow

Before pushing, verify that a Git remote is configured and the authentication token is valid. Follow the safe-push checklist in `.claude/skills/safe-push/SKILL.md`. Do not prune protected or ruleset-guarded branches; flag them for manual deletion in the GitHub UI.

## PowerShell commands and restricted edits

- Provide complete PowerShell commands, including cmdlet names and required parameters such as `-Method`.
- Resolve vault and file paths absolutely from the project root, never relative to the current working directory.
- Edits to `settings.json` and recursive deletes are hard-blocked by the auto-mode classifier. If required, explain the manual action for the user; do not retry through another write path.
