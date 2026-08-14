# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project state

The Chalkboard is a family-organization mobile app. The engineering plan is
settled; the app build has not started. This repo currently holds planning
artifacts only, under `Family App Documentation Review/`:

- `The Chalkboard v2.dc.html` -- interactive phone prototype and source of the
  design system (Nunito + Caveat fonts, purple palette).
- `Chalkboard SDLC Overview.dc.html`, `Chalkboard SDLC Plan.dc.html`,
  `Plan Review.dc.html` -- the planning decks.
- Exported outputs: `.pdf`, `.pptx`, `screenshots/`, `uploads/`, `.thumbnail`.

## Decided architecture

Authoritative source: `Chalkboard SDLC Overview.dc.html` and
`Chalkboard SDLC Plan.dc.html`. Read these before scaffolding anything.

- Clients: native Android first (Kotlin, Jetpack Compose, Room), then an iOS
  port (Swift, SwiftUI, GRDB). Not Flutter.
- Backend: one Go API (chi router, pgx, sqlc).
- Data: Postgres with row-level security, one-household-per-row isolation.
- Ops: self-hosted VPS, Docker Compose, reverse proxy, nightly off-box Postgres
  backups. Solo build, no fixed deadline.
- Offline sync engine planned. Design system rebuilt from the prototype into
  Compose + SwiftUI theme files; 44px minimum tap target throughout.

## Editing the current repo

- Edit: the `.dc.html` files (template markup and inline `<style>`).
- Never edit `support.js` -- it is generated ("GENERATED from
  dc-runtime/src/*.ts, do not edit"), the React-backed `<x-dc>` runtime.
- Never edit `deck-stage.js`, `doc-page.js`, `image-slot.js` -- copied omelette
  starters, overwritten on the next `copy_starter_component`. Their usage-doc
  header comments are the component reference.
- Treat `uploads/`, `screenshots/`, `.pdf`, `.pptx`, `.thumbnail` as generated
  artifacts, not source.

## Authoring a `.dc.html`

Each document is an omelette Design Component: an `<x-dc>` template rendered by
`support.js`. Template model:

- `<helmet>` -- head content (fonts, base styles).
- `sc-if value="{{ expr }}"` -- conditional blocks.
- `{{ binding }}` -- interpolation; `onClick="{{ handler }}"` -- event bindings.
- `<x-import ... from="./deck-stage.js">` -- embed the slide-deck component;
  slides are inline-styled `<section>` children.

The usage comments atop `deck-stage.js` (decks) and `doc-page.js` (flowing vs.
paginated documents) are the authoritative authoring docs.

## Build, run, test

Planning docs render in a browser through the omelette host; `support.js` is
rebuilt upstream (`cd dc-runtime && bun run build`), not here.

Backend (`backend/`, M1 skeleton -- see `backend/README.md`):

- Run the stack: `cp .env.example .env && docker compose up --build`
  (Postgres + Go API + Caddy). Health: `http://localhost:8080/healthz`.
- Build + test without local Go:
  `docker run --rm -v "$PWD/backend":/src -w /src golang:1.23-alpine sh -c
  "go mod tidy && go vet ./... && go build ./... && go test ./..."`.
- `go.sum` is generated on the first `go mod tidy`.

Android (`android/`, M1 skeleton -- see `android/README.md`): Kotlin + Compose
+ Room. Open `android/` in Android Studio (first sync generates the Gradle
wrapper, which is not committed) or run `gradle wrapper && ./gradlew
:app:assembleDebug`. The Android SDK is installed on the build box
(`~/AppData/Local/Android/Sdk`, platforms 34-36) with JDK 17, so
`./gradlew :app:compileDebugKotlin` and `:app:testDebugUnitTest` run locally.

## Agent skills

### Issue tracker

Issues and PRDs live as local markdown under `.scratch/<feature-slug>/` (no git
remote yet). See `docs/agents/issue-tracker.md`.

### Triage labels

Five canonical triage roles, default strings (`needs-triage`, `needs-info`,
`ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `CONTEXT.md` + `docs/adr/` at the repo root (created
lazily). See `docs/agents/domain.md`.

## Character Constraints
Never use non-ASCII characters (emojis, em-dashes, Unicode triangles/symbols) in source files or docs. A pre-commit hook blocks these. Use plain ASCII equivalents (e.g., '-' not em-dash, '->' not arrow).

## Testing & Build Discipline
After code changes, always run the build AND the test suite, and verify the actual output (do not treat exit 0 as a pass when a Docker/emulator/connection error may have occurred). Confirm tests are green before committing.

## Git & Push Workflow
Before attempting a push, verify a git remote is configured and the auth token is valid. Follow the safe-push checklist. Do not attempt to prune protected/ruleset-guarded branches; flag them for manual UI deletion instead.

## PowerShell Commands
Always emit complete PowerShell commands (include cmdlet name and required params like -Method). Resolve vault/file paths absolutely from the project root, never relative to CWD.

## Auto-mode Restrictions
Edits to settings.json and recursive deletes are hard-blocked by the auto-mode classifier; surface these to the user to run manually instead of retrying.