# Plan 30: iOS integration + nav wiring

**Wave:** 3 (runs alone, after Plans 27-29 commit)
**Consumes:** every feature screen type (Plans 21-29); every sync repo
(`RecipeSyncRepository`, `RequestSyncRepository`, `CalendarSyncRepository`,
`ProjectSyncRepository`, `HealthLogsSyncRepository`); every `<Name>Schema`
migration; `AppShell` + `AppShellDestinations` (Plan 19); `SyncScheduler` +
`SchemaMigration` (Plan 20).
**Produces:** live `AppDatabase` migrator assembly; populated `SyncScheduler`;
tab -> screen wiring; Home -> nested-screen navigation (projects, shopping,
chalky, settings).
**Owns exclusively:** `ios/App/RootView.swift`, `ios/App/Wiring.swift`.

## Goal

Connect the disjoint feature slices into a running app: build the real database
with every migration, register every sync repo with the scheduler, and route the
five tabs + Home's nested destinations to the real screens.

## Tasks

### Task 1: Composition root

- [ ] `ios/App/Wiring.swift` - an `AppEnvironment` that constructs `AppDatabase`
  with `[ItemsSchema.migration, CookbookSchema.migration, InboxSchema.migration,
  CalendarSchema.migration, ProjectsSchema.migration, HealthSchema.migration]`
  (plus the recipes migration from Plan 11), the `ApiClient`, and every store +
  VM + sync repo. Build the `SyncScheduler([...all Syncable repos...])`.

### Task 2: Tabs + nested nav

- [ ] Update `ios/App/RootView.swift`: when logged in, render `AppShell` with
  `AppShellDestinations` closures returning the real `HomeScreen`, `InboxScreen`,
  `CookbookScreen`, `CalendarScreen`, `HealthScreen`. Home's quick actions +
  cards navigate to `ShoppingScreen`, `ProjectsScreen`, `ChalkyScreen`,
  `SettingsScreen` via a `NavigationStack` + enum route.

### Task 3: Sync lifecycle + cross-store writes

- [ ] Trigger `syncScheduler.syncAll()` on login and on foreground; register the
  `BGAppRefreshTask` (Plan 20). Wire the two cross-store writes: Inbox
  `approveRequest` and Projects `pushSupplyToGrocery` both insert into the Home
  `items` store (pass its writer in via `AppEnvironment`).

### Task 4: End-to-end verify + stitch

- [ ] `ios/Tests/AppWiringTests.swift` - build `AppEnvironment` with an in-memory
  DB; assert all tables exist (every migration ran) and `syncScheduler` holds one
  entry per sync repo.
- [ ] Run `stitch` against the seam map for each pair in the batch.

## Verify

```bash
cd ios && xcodegen generate
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

Then launch on Simulator against `docker compose up`: log in (dev button), tap
every tab, generate a shopping list, send a Chalky message, confirm one
`syncAll()` round-trips a recipe change to the backend.

## Self-Review

- `AppDatabase` migrator includes every `<Name>Schema.migration` - no table
  missing (asserted).
- `SyncScheduler` holds every `Syncable` - nothing silently unsynced.
- `RootView` is the only file referencing all feature screen types - the single
  integration point, matching the ownership plan.
- This plan is where the batch's seams close; run `stitch` before marking done.
- Windows caveat: authored blind; the Simulator run is the real verify.
