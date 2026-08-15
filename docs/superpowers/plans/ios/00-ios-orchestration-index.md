# iOS port orchestration index (M13)

Dedicated wave decomposition of the iOS client. The iOS app mirrors the shipped
Android app against the same Go backend (one backend, two clients). Each plan is
sized to ~100k execution tokens.

## Context

Android is shipped: home, calendar+tasks, cookbook+randomizer, projects+
vacations, inbox (pantry/paper/requests + OCR), chalky chat, health, auth. The
backend exposes a stable `/v1/*` contract. iOS reimplements the same surfaces in
Swift + SwiftUI + GRDB, reusing the Android DTO files and Go handlers as the
canonical contract (no backend changes).

## Contract source of truth (per channel)

Each iOS sync channel consumes an existing endpoint. Canonical shape = the
Android DTO plus the Go handler. iOS DTOs must match these exactly.

| Channel | Endpoint | Android DTO | Go handler |
|---------|----------|-------------|------------|
| Groceries/inbox | `POST /v1/sync` | `data/sync/SyncDtos.kt` | `internal/httpapi/sync_handlers.go` |
| Calendar | `POST /v1/calendar/sync` | `data/calendar/CalendarDtos.kt` | `calendar` handler |
| Projects | `POST /v1/projects/sync` | `data/projects/ProjectDtos.kt` | `projects_handlers.go` |
| Recipes | `POST /v1/recipes/sync` | `data/cookbook/RecipeDtos.kt` | `recipes_handlers.go` |
| Health | `POST /v1/health/steps` | `data/health/HealthSteps*.kt` | `health_handlers.go` |
| Chalky | `POST /v1/chalky/chat` | `data/chalky/ChalkyDtos.kt` | `chalky_handlers.go` |
| OCR | `POST /v1/inbox/ocr` | `data/inbox/ocr/OcrDtos.kt` | `inbox_handlers.go` |
| Auth | `/v1/households`, `/v1/auth/*`, `/v1/invites*` | `data/remote/AuthDtos.kt` | `auth_handlers.go` |

Sync protocol (CRDT, per-field `updatedTs` last-writer-wins + server `cursor`):
canonical impl is `data/sync/SyncRepository.kt` + `ItemMerge.kt` /
`CalendarMerge.kt`. iOS mirrors this behavior.

## Budget bands

Same as the Android orchestration: 4-8 tasks, 15-25 steps, 6-10 files, 1-3 test
runs, 1-4 new surfaces per plan. Recalibrate after iOS-01/02 execute (Xcode
build times and Swift verbosity may shift the file band up).

## Collision rule (binding)

Before editing any file, run `git status <path>` and `git log -1 <path>` to
confirm no other plan's agent has an in-flight change. On collision, stop and
report.

## Wave / plan table

| # | Slice | Wave | Owns (exclusive) | Consumes | Produces |
|---|-------|------|------------------|----------|----------|
| ios-01 | App shell + theme + networking + auth | 1 | `ios/Chalkboard.xcodeproj`, `ios/App/**`, `ios/Theme/**`, `ios/Networking/**`, `ios/Auth/**` | prototype tokens; `/v1/households`, `/v1/auth/*`, `/v1/invites*` | app shell; SwiftUI theme; `ApiClient` (URLSession+Codable); Keychain token store; login/signup/accept-invite |
| ios-02 | Local store + offline sync engine | 2 | `ios/Store/**`, `ios/Sync/**` | `ApiClient` (ios-01); `/v1/sync` + `SyncDtos` | GRDB store; `PendingMutation` queue; CRDT merge (per-field `updatedTs`) + cursor; `SyncEngine` API; groceries tracer channel |
| ios-03 | Inbox (pantry/paper/requests + OCR) | 3 | `ios/Features/Inbox/**` | `SyncEngine` (ios-02); `/v1/sync`, `/v1/inbox/ocr` | inbox screen; pantry/paper/requests; receipt scan + restock |
| ios-04 | Cookbook + randomizer + allergens | 3 | `ios/Features/Cookbook/**` | `SyncEngine` (ios-02); `/v1/recipes/sync` | recipe list/detail; dinner randomizer; allergen filter + warnings |
| ios-05 | Calendar + tasks | 3 | `ios/Features/Calendar/**` | `SyncEngine` (ios-02); `/v1/calendar/sync` | month grid + agenda; tasks segment; conflict resolve; appointment fields |
| ios-06 | Projects + vacations | 3 | `ios/Features/Projects/**` | `SyncEngine` (ios-02); `/v1/projects/sync` | projects/steps/supplies; vacation subtype |
| ios-07 | Health | 3 | `ios/Features/Health/**` | `SyncEngine` (ios-02); `/v1/health/steps`; HealthKit | steps sync; workout generator; pet-walk streak |
| ios-08 | Chalky chat | 3 | `ios/Features/Chalky/**` | `ApiClient` (ios-01); `/v1/chalky/chat`; local stores for context | chat screen; household context builder |
| ios-09 | Home dashboard | 4 | `ios/Features/Home/**` | all feature stores (03-08) | tonight card; reminders banner; tips; quick actions |

## Seam map (stitch checklist)

- ios-01 -> ios-02: `SyncEngine` uses `ApiClient` for transport; auth token from
  Keychain injected into every request.
- ios-02 -> ios-03..08: every feature adds its GRDB tables + a sync channel via
  the `SyncEngine` mutation-queue + merge pattern; no feature invents its own
  networking.
- ios-09 consumes the feature stores (03-08); it renders, does not own their sync.
- Backend contract parity: each iOS channel's Codable DTO must field-match the
  Android DTO in the table above. `stitch` diffs iOS DTO vs Android DTO per
  channel.

## File-ownership disjointness

- Wave 3 (03-08): one `ios/Features/<name>/` dir per plan + no shared file
  outside `ios/Sync` (read-only consumption). Disjoint.
- ios-09 is Wave 4 because it reads every feature store; running it parallel with
  03-08 would race their store definitions.

## Verification per plan

- `cd ios && xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test`
- XCTest for pure logic (merge, randomizer, allergen match, reminders) mirroring
  the Android unit tests.
- Contract parity check: decode a recorded backend response fixture into the iOS
  DTO; fields must round-trip.

## Execution

Subagent-driven-development, one subagent per plan, reviewed at wave boundaries.
Run `stitch` on adjacent pairs (ios-01/02, then each feature vs ios-02) after
each wave. iOS needs macOS + Xcode; this cannot be built or verified on the
current Windows box -- execute on a Mac.
