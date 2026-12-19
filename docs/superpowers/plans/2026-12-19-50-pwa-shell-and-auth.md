# Plan 50: PWA shell and auth

**Status:** built 2026-12-19 on feat/pwa-shell-auth; Go tests + Caddy validate green; needs Pi deploy + iPhone check (Plan 54)
**Depends on:** Plan 49 committed
**Owns:** `backend/internal/httpapi/web/**` (shell files), `backend/internal/httpapi/webapp.go`, `deploy/Caddyfile`

## Goal

An installable, online-only web app at `/app/` where a user can sign up,
join with an invite code, log in and out, and land on an empty home screen.

## Steps

1. **Read first:** auth handlers under `backend/internal/httpapi` and the
   Android auth DTOs. Findings: signup, login and accept-invite return
   `{token, user_id, household_id}`; one opaque bearer token, no refresh.
2. **Embed + serve:** `//go:embed web` and a handler at `/app/*` in
   `webapp.go` (pattern: `guide.go`). Unknown paths return 404; the router
   is hash-based so reloads need no server fallback.
3. **Shell files:** `index.html`, `style.css` (purple palette, Nunito/Caveat,
   44px touch targets from the Android theme), `app.js`, `router.js` (hash routes like `#/home`, no server fallback needed), `dom.js` (safe element builder), `auth.js`,
   `api.js` (fetch wrapper, bearer token, 401 -> login; there is no refresh endpoint, auth is one opaque token),
   `manifest.webmanifest` (name, icons, `display: standalone`),
   `sw.js` (install + activate only, no fetch caching), apple-touch-icon and
   `apple-mobile-web-app-*` meta tags.
4. **Route table:** `router.js` maps each area to `js/<area>.js` (home, calendar,
   shopping, lists, cookbook, mealplan), each exporting `render(container)`.
   Every file is a "Coming soon" stub; Wave 2 overwrites its own files and
   never edits `router.js`. Five tabs show in the bar (Home, Calendar,
   Cookbook, Shopping, Lists); Meal plan is reached from Cookbook (Plan 53 adds the link).
5. **Auth screens:** welcome, create household, join with invite, log in,
   log out. Token in `localStorage` (iOS may clear after about 7 idle days;
   user logs in again).
6. **Caddy CSP:** `default-src 'none'` blocks the app. Add a `handle /app/*`
   (and the manifest/sw paths) with a CSP of `default-src 'self';
   connect-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'`.
   Done with `header @webapp` plus `header ?Content-Security-Policy` (default only) in both Caddyfiles; the API policy is unchanged. Verified against a live Caddy. No inline script or style anywhere.
7. **Tests:** Go test that `/app/` and `/app/manifest.webmanifest` return 200
   with correct content types that unknown paths and directories return 404, and that no embedded HTML has inline script or style (CSP guard).

## Done when

`go test` green; on the Pi the app loads over HTTPS, a new household can be
created and logged into, and Safari offers "Add to Home Screen".
