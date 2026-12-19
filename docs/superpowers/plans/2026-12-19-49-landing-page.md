# Plan 49: Landing page and Android redirect

**Status:** code written 2026-12-19, not yet run (no Go or Docker daemon on the PC)
**Depends on:** nothing
**Owns:** `backend/internal/httpapi/landing.go`, `landing_test.go`, one route line in `server.go`

## Goal

`GET /` on the API host sends Android phones to Google Play and shows everyone
else a small page with the Play link, guide, privacy policy, and an iPhone
"web version coming" note.

## Steps

- [x] `landing.go`: UA contains "Android" -> 302 to the Play URL; else `writePage`.
- [x] `landing_test.go`: Android redirect, desktop 200 with the Play link.
- [x] `r.Get("/", s.handleLandingPage)` in `server.go`.
- [ ] Run `gofmt -l`, `go vet ./...`, `go test ./internal/httpapi` (CI or a machine with Go).
- [ ] Plan 54 swaps the "coming soon" line for a link to `/app/`.

## Notes

- The user also has their own HTML showcase page. Its content is in Plan 54;
  this `/` page is the API host's fallback and can stay minimal.
- Play link works only for closed-testing testers until production access.
