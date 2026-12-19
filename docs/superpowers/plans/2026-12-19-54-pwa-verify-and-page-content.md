# Plan 54: Verify on iPhone and publish page content

**Status:** not-started
**Depends on:** Plans 50-53 committed, deployed to the Pi
**Owns:** `/` landing copy in `landing.go`, the user's showcase HTML page content

## Steps

1. Deploy on the Pi (`git pull`, `docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build`).
2. User tests on a real iPhone: Safari -> `/app/` -> Add to Home Screen ->
   sign up, join with invite, each v1 screen, background the app and return.
   Record results here. iOS behavior cannot be verified from the PC.
3. Fix issues found; one fix round per area before escalating.
4. Flip the copy: replace "web version is coming" with a link to `/app/`
   in `landing.go` and on the user's showcase page.
5. Showcase page content (feature grid + screenshots), as agreed 2026-12-19:
   hero, platform badges (Android: available; iPhone: web app), eight cards
   (Today, Calendar, Cookbook and meal plan, Shopping and lists, Kid requests,
   Receipt scanning and pantry, Health, Ask Chalky Plus), a trust strip
   (offline on Android, private per household, roles enforced on the server),
   footer links to `/guide`, `/privacy`, `/delete-account`.
6. iPhone copy must not promise Android-only features (receipt scan, pantry,
   health, Chalky); mark them "Android".
7. User supplies screenshots. Optional domain: one extra Caddy site block plus
   a CORS origin, done when the user is ready.

## Done when

The iPhone checklist passes on a real device, and the landing and showcase
pages link to `/app/`.
