# Plan 11: iOS foundation

**Wave:** 5 (depends on backend contracts settled by Waves 1-4)
**Consumes:** all `/v1/*` backend contracts (same shapes the Android client
consumes); design tokens from the prototype
`Family App Documentation Review/The Chalkboard v2.dc.html`.
**Produces:** iOS app shell; SwiftUI theme (purple palette, Nunito + Caveat,
44pt tap target); GRDB store + offline sync engine mirroring Android's CRDT
merge + mutation queue; auth screens (login/signup/accept-invite).
**Owns exclusively:** `ios/**`.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Stand up the iOS client to the point where auth works and one synced entity
round-trips, matching the Android sync semantics against the same backend.

## Architecture / tech stack

Swift + SwiftUI + GRDB. Sync mirrors Android: local mutation queue, per-field
timestamp (`updatedTs`) merge, server cursor. Networking via URLSession +
Codable against the existing `/v1/*` endpoints.

## Steps

- [ ] Scaffold the Xcode project under `ios/` (SwiftUI app, GRDB dependency via
  SPM). Add `ios/README.md`.
- [ ] SwiftUI theme: color tokens, typography (bundle `Nunito`/`Caveat`), shapes,
  44pt minimum tap target. Mirror `android/.../ui/theme` values from the
  prototype.
- [ ] GRDB store: schema for one entity (recipes) + a `PendingMutation` table;
  migrations.
- [ ] Sync engine: mutation queue + CRDT merge (port the Android `updatedTs`
  tiebreaker and cursor protocol); URLSession client hitting `POST /v1/recipes/sync`
  and `POST /v1/auth/*`, `POST /v1/households`, `POST /v1/invites/accept`.
- [ ] Auth screens: login, signup, accept-invite, wired to a keychain-backed
  token store.
- [ ] Tests: XCTest for the merge function (mirrors Android randomizer/merge
  tests) and the mutation-queue flush.

## Verify

```bash
cd ios && xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-review

- Sync merge is a pure, unit-tested function matching Android's tiebreaker.
- Consumes the identical `/v1/*` contract shapes as Android (verify against the
  Retrofit `ChalkboardApi.kt` definitions).
- Token stored in Keychain, not plaintext.
- Theme values match the prototype tokens, not approximations.

## Note

M13 iOS is a full sub-project. Before executing this wave, run a dedicated
`parallel-wave-planning` pass scoped only to iOS to size each mirror screen
(home, inbox, cookbook, calendar, health, projects, chalky) as its own Wave 6
plan. This plan covers only the foundation.
