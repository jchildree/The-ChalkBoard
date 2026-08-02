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

None in-repo yet. A `.dc.html` renders in a browser through the omelette host;
`support.js` is rebuilt upstream (`cd dc-runtime && bun run build`), not here.

Once M1 scaffolding lands (Go API + Android app per the SDLC plan), add the
concrete build/run/test commands to this section.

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
