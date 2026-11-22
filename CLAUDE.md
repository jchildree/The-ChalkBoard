# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

The Chalkboard is an active family-organization app build, not a planning-only repository. Android is the primary client, the Go/Postgres backend has substantial feature implementations, and the app build has started. The iOS client is a separate macOS/Xcode effort and remains unverified until it is built and tested on a Mac.

As of 2026-11-22, the latest backend GitHub Actions run on `main` (2026-11-09) completed successfully. The backend workflow validates Go formatting, vet, build, and tests. Check the current workflow run before making claims about CI status; a passing backend workflow does not validate Android or iOS.

Some top-level component READMEs still contain early M1/skeleton descriptions that no longer match the implemented code and plans. Treat them as setup references only where current, and verify feature and build status in source, tests, current workflow configuration, and the latest relevant plan/status records. Update stale documentation when a code change materially changes its instructions or stated status.

## Project layout

- `android/` -- primary Android client: Kotlin, Jetpack Compose, Room, Retrofit, DataStore, and WorkManager. It contains the main family-organization feature set, including auth, home, calendar/tasks, cookbook and meal planning, shopping, inbox, health, settings, and offline sync. Verify actual implementation and test coverage before claiming an individual feature is complete.
- `backend/` -- Go API using chi and pgx, with Postgres migrations, household-scoped data access and RLS, auth, sync, and feature handlers/stores. Migrations are under `backend/db/migrations/`; integration tests may require services or configuration.
- `ios/` -- SwiftUI/GRDB client intended to mirror Android against the same API. It requires macOS and Xcode. Its README currently marks the client unverified; do not claim it builds or is production-ready until built and tested on macOS.
- `deploy/`, `docker-compose.yml`, `docker-compose.override.yml` -- local stack and deployment/restore configuration. Review current scripts, compose configuration, and documentation before making operational claims.
- `Family App Documentation Review/` -- original interactive prototype and planning documents. `The Chalkboard v2.dc.html` remains the visual reference; the SDLC Overview and Plan are architectural/planning references, not proof of current implementation status.
- `docs/superpowers/plans/` -- implementation plans and orchestration status for backend, Android, operations, and iOS. These are useful progress records but may lag code; reconcile them with source, tests, and CI.
- `docs/superpowers/adrs/` -- accepted architecture decisions. Read relevant decisions before changing established behavior.
- `docs/agents/` -- repository conventions for local issue tracking, triage labels, and domain documentation.
- `.claude/` -- installed Claude Code skills, agents, and hooks. `Claud-itect-Skill-main/` is the corresponding skill-pack source copy. Keep source and installed copies aligned when intentionally changing the skill pack.

## Architecture and implementation guidance

- Android is the primary client. Preserve native Kotlin/Compose/Room architecture; do not replace it with Flutter.
- iOS is a SwiftUI/GRDB port and uses the same Go API contracts. Android DTOs and backend handlers are current contract references; verify both sides when changing API fields. The iOS code is not verified until built and tested with Xcode.
- The backend is a single Go API with Postgres. Maintain household isolation and row-level security for household data. Follow existing transaction and household-context patterns in handlers and stores.
- Offline operation is implemented. Check the relevant Room entities, pending-mutation queues, sync repositories/workers, merge policies, and server sync endpoints before changing sync behavior.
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

Run builds and tests for every affected component. Verify actual tool output, including integration-test dependencies; do not count a command as passing if it exited early due to Docker, SDK, emulator, or connection errors. Check the component README and workflow for current commands, especially when older setup docs conflict with the repository.

### Android

The Gradle wrapper is committed under `android/gradlew` and `android/gradlew.bat`. With JDK 17 and a configured Android SDK, run from `android/`:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

A local Android SDK path belongs in the ignored `android/local.properties`; do not commit machine-specific paths. See `android/README.md` for Android Studio setup and module details, but verify its M1-era feature/status descriptions against current source.

### Backend

See `backend/README.md` and `.github/workflows/backend.yml` for current stack, build, and test commands. The backend workflow runs formatting validation, `go vet ./...`, `go build ./...`, and `go test ./...`. Some tests may need Postgres or other integration dependencies; verify the logs and test output rather than relying only on the workflow conclusion.

### iOS

Build and test on macOS with Xcode. Follow `ios/README.md` to install/use XcodeGen, generate `Chalkboard.xcodeproj`, and run the `Chalkboard` scheme. The repository's iOS status is unverified until a successful build and test run is recorded on macOS.

### Local stack

The root compose setup starts development services. Use `.env.example` and current deployment/backend documentation to configure it. Do not commit populated secrets or local `.env` files.

## Plans, issue tracking, and domain docs

- Check `docs/superpowers/plans/.orchestration-status.md` and the relevant plan/index before starting planned work. The current status record marks plans 01-10 and 41-46 done, plan 11 (iOS foundation) in review and awaiting Mac/Xcode verification, and iOS feature screens deferred to a planning pass. This record can lag implementation; reconcile it with source, tests, and CI before relying on its completion label.
- Feature issues and PRDs use local Markdown under `.scratch/<feature-slug>/`; follow `docs/agents/issue-tracker.md`. This is a local convention, not a GitHub issue tracker.
- The canonical triage role strings are `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, and `wontfix`; see `docs/agents/triage-labels.md`.
- Domain documentation uses a root `CONTEXT.md` and `docs/adr/` when needed. See `docs/agents/domain.md` and existing accepted decisions under `docs/superpowers/adrs/` before adding or changing architecture.

## Character constraints

Never use non-ASCII characters in source files or documentation. A pre-commit hook blocks these. Use ASCII equivalents such as `-` and `->`.

## Git and push workflow

Before pushing, verify that a Git remote is configured and the authentication token is valid. Follow the safe-push checklist in `.claude/skills/safe-push/SKILL.md`. Do not prune protected or ruleset-guarded branches; flag them for manual UI deletion instead.

## PowerShell commands and restricted edits

- Provide complete PowerShell commands, including cmdlet names and required parameters such as `-Method`.
- Resolve vault and file paths absolutely from the project root, never relative to the current working directory.
- Edits to `settings.json` and recursive deletes are hard-blocked by the auto-mode classifier. If required, explain the manual action for the user; do not retry through another write path.
