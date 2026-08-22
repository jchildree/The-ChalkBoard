# Orchestration index: 2026-08-21 iOS feature screens (Wave 6)

Mirror the shipped Android feature surface onto the iOS foundation (SwiftUI +
GRDB + per-entity `updatedTs` LWW sync). The iOS foundation already has: theme
scaffold, auth (login/signup/accept-invite) + Keychain token store, `ApiClient`
(URLSession, snake_case strategy, bearer), and the recipes GRDB store + sync
(Plan 11, commit `ac8d7cf`). This batch adds shared UI + generic sync scheduler,
then each feature screen as a vertical slice, then the aggregator screens + final
wiring.

Plan numbers continue the global sequence after 18 (2026-08-16 batch). This is
Wave 6 in the program roadmap; "waves" below are the internal execution waves of
THIS batch (1-3).

## Decisions

- Port target: parity with Android feature screens, same `/v1/*` contracts. No
  new backend work; every DTO mirrors an existing Go JSON shape.
- Each feature is a vertical slice: SwiftUI screen + `ObservableObject` VM +
  Codable DTOs + GRDB entity + a per-entity sync repo (copy the recipe pattern)
  + its own GRDB migration file + tests. Owns `ios/Features/<Name>/**`.
- No giant shared sync file. Generic pieces (a `Syncable` protocol, a
  `SyncScheduler`, and a migration registry) live in Wave 1; features plug in.
- Migrations are modular: each feature ships `XxxSchema.swift` exposing its
  migration; the live migrator is assembled in the final wiring plan. Feature
  plans unit-test against an in-memory DB built with their own migration, so
  each is testable in isolation before wiring.
- Cross-cutting client logic ported as pure functions (conflict resolver,
  workout generator, walk streak, pantry match, restock, recipe scaler,
  reminders, allergen filter) - each unit-tested, mirroring the Android pure fn.
- Platform swaps: Room->GRDB, Retrofit->URLSession (done), Health Connect->
  HealthKit, FusedLocation->CoreLocation, Play Billing->StoreKit 2 (stub, as
  Android stubs it), WorkManager->BGTaskScheduler + foreground timer.

## Wave / plan table

| # | Slice | Wave | Owns (exclusive) | Consumes | Produces | Status |
|---|-------|------|------------------|----------|----------|--------|
| 19 | Shared UI components + app shell | 1 | `ios/Components/**`, `ios/Theme/**`, `ios/App/AppShell.swift` | theme tokens (existing) | `ChalkButton/ChalkTextField/ChalkCard/ChalkBadge/ScreenScaffold`; `AppShell` tab container; finalized type scale | not-started |
| 20 | Generic sync scheduler + DB registry | 1 | `ios/Sync/**`, `ios/Data/AppDatabase.swift`, `ios/Data/Syncable.swift`, `ios/Data/ItemsStore.swift` | `ApiClient` (Plan 11); `AppDatabase` (Plan 11) | `Syncable` protocol; `SyncScheduler.syncAll()`; `SchemaMigration` registry; `RecipeSyncRepository: Syncable`; shared grocery `items` store (`ItemsStore` + `ItemsSchema.migration`) | not-started |
| 21 | Cookbook screen | 2 | `ios/Features/Cookbook/**` | components (19); recipes store + `scaleParsed` (Plan 11); `Syncable` (20) | `CookbookScreen`; allergen filter, pantry match, scaler ports; `DinnerPin` store | not-started |
| 22 | Inbox: pantry/paper/requests + OCR | 2 | `ios/Features/Inbox/**` | components (19); `Syncable` + registry (20) | `InboxScreen`; `Pantry/Paper/Request` stores + `RequestSyncRepository`; OCR call; `restockPantry` port | not-started |
| 23 | Calendar events + tasks | 2 | `ios/Features/Calendar/**` | components (19); `Syncable` + registry (20) | `CalendarScreen`; `CalendarEvent`/`Task` stores + `CalendarSyncRepository`; `resolveConflicts` port | not-started |
| 24 | Projects (project/steps/supplies) | 2 | `ios/Features/Projects/**` | components (19); `Syncable` + registry (20) | `ProjectsScreen`; `Project/Step/Supply` stores + `ProjectSyncRepository` | not-started |
| 25 | Health: weight/walks/workouts | 2 | `ios/Features/Health/**` | components (19); `Syncable` + registry (20) | `HealthScreen`; `Weight/Walk` stores + `HealthLogsSyncRepository`; workout generator, walk streak, HealthKit + CoreLocation ports | not-started |
| 26 | Settings + RBAC + billing | 2 | `ios/Features/Settings/**` | components (19) | `SettingsScreen`; `EntitlementRepository` (GET/verify); tips pref; StoreKit stub | not-started |
| 27 | Shopping | 3 | `ios/Features/Shopping/**` | components (19); recipes + scaler (21); calendar events (23) | `ShoppingScreen`; aggregate call; aisles GET/PUT; pantry cross-out | not-started |
| 28 | Home dashboard | 3 | `ios/Features/Home/**` | recipes/dinner (21); pantry/requests (22); calendar (23); projects (24); items store (20) | `HomeScreen`; dinner spinner; reminders port | not-started |
| 29 | Chalky assistant | 3 | `ios/Features/Chalky/**` | all feature stores (21-24) | `ChalkyScreen`; `assembleContext`; `POST /v1/chalky/chat` | not-started |
| 30 | Integration + nav wiring | 3 | `ios/App/RootView.swift`, `ios/App/Wiring.swift` | every screen type (21-29); every sync repo (20-25) | live `AppDatabase` migrator assembly; `SyncScheduler` registry population; tab->screen + Home->nested nav | not-started |

## Collision rule (binding)

Before editing any file, run `git status <path>` and `git log -1 <path>` to
confirm no other plan's agent has an in-flight or uncommitted change to it. On
collision, stop and report rather than editing.

## File-ownership disjointness

- Wave 1: Plan 19 (`Theme/`, `Components/`, `App/AppShell.swift`) vs Plan 20
  (`Sync/`, `Data/AppDatabase.swift`, `Data/Syncable.swift`). Plan 20 refactors
  `AppDatabase` to iterate a migration registry; Plan 19 never touches `Data/`.
  Disjoint.
- Wave 2: Plans 21-26 each own `ios/Features/<Name>/**` exclusively. No feature
  edits another's folder, `AppDatabase`, `RootView`, or `AppShell`. Each ships
  its own `<Name>Schema.swift` migration; none edits the shared migrator (that
  is Plan 30). Disjoint by construction.
- Wave 3: Plans 27-29 own their own feature folders; Plan 30 alone owns the two
  wiring files (`RootView.swift`, `Wiring.swift`). Disjoint.

`RootView.swift` is edited only by Plan 30. Feature screens are referenced by
type name from `Wiring.swift`, so no feature plan edits shared nav files.

## Budget bands (calibrated for this codebase)

- Tasks per plan: 4-8; bite-sized steps: 15-25; files created/modified: 6-10;
  test-suite runs: 1-2 (iOS `xcodebuild test`); new screens/migrations: 1-3.
- Plan 25 (Health) sits at the top of the band (HealthKit + CoreLocation +
  workout generator + weight chart + two log types). If an executing session
  compacts before its last task, split into 25a (weight + workouts) and 25b
  (walks + GPS + HealthKit); the two share only the `HealthScreen` container,
  which 25a owns and 25b extends via a subview file.
- Recalibrate after Wave 1 executes: record real end-of-plan context here.

## Seam map (stitch checklist)

- 19 -> 21..29: shared components API. Check: each screen builds against
  `ChalkButton`/`ChalkTextField`/`ChalkCard`/`ScreenScaffold` signatures exactly.
- 20 -> 21..25: `Syncable { func sync() async throws }` + `SyncScheduler`
  registration + `SchemaMigration` shape. Check: each feature sync repo conforms
  to `Syncable` and its migration registers without editing `AppDatabase`.
- 11 -> 21: recipes store + `scaleParsed`/`ParsedRecipeDto`. Check: Cookbook
  detail renders `parsed`, scaler stepper feeds `scaleParsed`.
- 21 -> 27: recipe list + `scaleParsed` feed Shopping's recipe multiselect +
  scale param. Check: chosen scale equals the aggregate `scale` sent.
- 23 -> 27: calendar events feed Shopping calendar-range mode. Check: range
  filter returns the pinned dinner (parity with Android limitation).
- 21/22/23/24 -> 28: Home reads recipe/dinner, pantry/requests, calendar,
  projects stores. Check: each store exposes a read API Home consumes; dinner
  spinner writes `DinnerPin` (owned by 21).
- 21-24 -> 29: Chalky `assembleContext` reads the same stores. Check: context
  builder compiles against every store's read API.
- (21-29) -> 30: every screen type + sync repo exists and is referenced by
  `Wiring.swift`; `RootView` tabs resolve to real screens; migrator includes
  every `<Name>Schema.migration`. Check: app launches, all tabs render, one
  full `syncAll()` round-trips.

## Execution

Subagent-driven-development. Wave 1 (Plans 19, 20) in parallel; review + commit.
Wave 2 (Plans 21-26) in parallel; review at the boundary; commit. Wave 3 (27-29
in parallel, then 30 alone) ; commit. Run `stitch` on each seam pair after each
wave. Real verification requires a Mac (`xcodegen generate` +
`xcodebuild ... test`); the executing sessions author blind and mark plans
in-review until a Mac run confirms green.
