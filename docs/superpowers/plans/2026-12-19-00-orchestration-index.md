# Orchestration Index - Public landing page and iPhone web app (Plans 49-54)

Goal: Android visitors reach Google Play; iPhone users get an installable web
app (PWA) that talks to the same Go API. No new framework, no build step.

## Decisions (made 2026-12-19)

- PWA scope v1: login + invite join, Home + Calendar/tasks, Shopping + Lists,
  Cookbook + meal plan. Everything else stays Android-only.
- Online only. No offline queue, no data caching. The service worker exists
  only so iOS treats the site as installable.
- Lives at `/app/` on the API host (same origin, no CORS work). Embedded in the
  Go binary like `/guide`. Plain HTML/CSS/JS, no framework, no build.
- No web push in v1 (backend sends none).
- Play link is the Android download target (closed testing until production).

## Wave structure

### Wave 1 (execute alone, commit before Wave 2)

| Plan | File | Description |
|------|------|-------------|
| 49 | `2026-12-19-49-landing-page.md` | `GET /` landing + Android redirect (code written, unverified) |
| 50 | `2026-12-19-50-pwa-shell-and-auth.md` | `/app/` shell, router, API client, auth screens, Caddy CSP |

### Wave 2 (parallel, no file conflicts)

| Plan | File | Exclusive files |
|------|------|-----------------|
| 51 | `2026-12-19-51-pwa-home-calendar.md` | `web/js/home.js`, `web/js/calendar.js` |
| 52 | `2026-12-19-52-pwa-shopping-lists.md` | `web/js/shopping.js`, `web/js/lists.js` |
| 53 | `2026-12-19-53-pwa-cookbook-mealplan.md` | `web/js/cookbook.js`, `web/js/mealplan.js` |

Plan 50 owns every shared file (`index.html`, `app.js`, `api.js`, `router.js`,
`style.css`, `sw.js`, `manifest.webmanifest`, the Go embed handler). Wave 2
plans only add their own modules and one line each in the route table that
Plan 50 leaves as a stub per module.

### Wave 3

| Plan | File | Description |
|------|------|-------------|
| 54 | `2026-12-19-54-pwa-verify-and-page-content.md` | Real-iPhone test, showcase page copy, flip "coming soon" |

## Collision rule

Wave 2 plans must not edit Plan 50's files except their stub route line.
Every Wave 2 plan starts by reading the matching Go handlers and Android DTOs;
do not guess field names.
