# Plan 50: PWA shell and auth

**Status:** not-started
**Depends on:** Plan 49 committed
**Owns:** `backend/internal/httpapi/web/**` (shell files), `backend/internal/httpapi/webapp.go`, `deploy/Caddyfile`

## Goal

An installable, online-only web app at `/app/` where a user can sign up,
join with an invite code, log in and out, and land on an empty home screen.

## Steps

1. **Read first:** auth handlers under `backend/internal/httpapi` and the
   Android auth DTOs. Record exact request/response fields and the
   refresh-token behavior before writing any client code.
2. **Embed + serve:** `//go:embed web` and a handler at `/app/*` in
   `webapp.go` (pattern: `guide.go`). Serve `index.html` for unknown
   `/app/*` paths so the hash or path router works on reload.
3. **Shell files:** `index.html`, `style.css` (purple palette, Nunito/Caveat,
   44px touch targets from the Android theme), `app.js`, `router.js`,
   `api.js` (fetch wrapper, bearer token, one refresh retry, 401 -> login),
   `manifest.webmanifest` (name, icons, `display: standalone`),
   `sw.js` (install + activate only, no fetch caching), apple-touch-icon and
   `apple-mobile-web-app-*` meta tags.
4. **Route table:** `router.js` lists a module per area (home, calendar,
   shopping, lists, cookbook, mealplan). Each is a stub that shows
   "Coming soon" so Wave 2 can fill one file each.
5. **Auth screens:** welcome, create household, join with invite, log in,
   log out. Token in `localStorage` (iOS may clear after about 7 idle days;
   user logs in again).
6. **Caddy CSP:** `default-src 'none'` blocks the app. Add a `handle /app/*`
   (and the manifest/sw paths) with a CSP of `default-src 'self';
   connect-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'`.
   Leave the API policy unchanged. No inline script or style anywhere.
7. **Tests:** Go test that `/app/` and `/app/manifest.webmanifest` return 200
   with correct content types and that an unknown `/app/x` serves the shell.

## Done when

`go test` green; on the Pi the app loads over HTTPS, a new household can be
created and logged into, and Safari offers "Add to Home Screen".
