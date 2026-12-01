# Plan 20: iOS generic sync scheduler + DB migration registry

**Wave:** 1 (parallel with Plan 19)
**Consumes:** `ApiClient` (Plan 11); `AppDatabase` + `RecipeSyncRepository`
(Plan 11).
**Produces:** `Syncable` protocol; `SyncScheduler` (`syncAll()`, foreground +
`BGTaskScheduler`); `SchemaMigration` registry so features register tables
without editing `AppDatabase`; `RecipeSyncRepository: Syncable` conformance; the
shared grocery `items` store (`GroceryItem` + `items` migration) that Inbox (22),
Projects (24), and Home (28) all read/write.
**Owns exclusively:** `ios/Sync/**`, `ios/Data/AppDatabase.swift`,
`ios/Data/Syncable.swift`, `ios/Data/ItemsStore.swift`.

## Goal

One place triggers all entity syncs (mirroring Android `SyncRepository.sync*()`
+ `SyncWorker`), and features register their GRDB tables without touching the
shared `AppDatabase`. This removes the only shared-file collision the feature
plans would otherwise hit.

## Architecture / tech stack

GRDB + Swift concurrency. `Syncable` is the per-entity contract each feature
sync repo already fits (recipes does). `SchemaMigration` is a value each feature
provides; `AppDatabase` runs an injected array. `SyncScheduler` fans out over a
registered `[Syncable]`. Background refresh via `BGTaskScheduler`; foreground
via a `Timer` on 15-minute parity with Android.

## Reference (mirror these)

- `android/.../data/sync/SyncRepository.kt:70-708` (the per-entity sync loop).
- `android/.../data/sync/SyncWorker.kt:15-58` (15-min periodic + on-demand).

## Tasks

### Task 1: Syncable protocol

- [ ] `ios/Data/Syncable.swift`:

```swift
protocol Syncable {
    var name: String { get }
    func sync() async throws
}
```

- [ ] Conform `RecipeSyncRepository` (extension in `ios/Data/`): `name = "recipes"`,
  `sync()` already exists (wrap the `@discardableResult` one).

### Task 2: Migration registry

- [ ] Add `ios/Data/SchemaMigration.swift`:

```swift
struct SchemaMigration {
    let id: String
    let migrate: (GRDB.Database) throws -> Void
}
```

- [ ] Refactor `ios/Data/AppDatabase.swift` so `init` / factories take
  `migrations: [SchemaMigration]` and register each on the `DatabaseMigrator`.
  Keep the recipes migration as the default when none passed (back-compat with
  Plan 11 tests). `AppDatabase.onDisk(migrations:)` / `.inMemory(migrations:)`.

### Task 3: Sync scheduler

- [ ] `ios/Sync/SyncScheduler.swift`:

```swift
@MainActor
final class SyncScheduler: ObservableObject {
    private let syncables: [Syncable]
    @Published var lastError: String?
    init(_ syncables: [Syncable]) { self.syncables = syncables }
    func syncAll() async {
        for s in syncables {
            do { try await s.sync() } catch { lastError = "\(s.name): \(error)" }
        }
    }
}
```

- [ ] `ios/Sync/BackgroundSync.swift` - register a `BGAppRefreshTask`
  (`org.greensidegaming.chalkboard.sync`) that calls `syncAll()`; schedule ~15 min. Guard on
  `isLoggedIn`.

### Task 4: Shared grocery items store

- [ ] `ios/Data/ItemsStore.swift` - GRDB `GroceryItem` record (mirror Android
  item entity: id, name, checked, quantity, category, per-field ts, updatedTs,
  deleted, rowVersion) + a `SchemaMigration` (`items` table) exposed as
  `ItemsSchema.migration`. Provide `addItem`/`observeAll` read-write API. This is
  the shared checklist Inbox `approveRequest` and Projects `pushSupplyToGrocery`
  write into and Home displays. Item sync (`/v1/sync`) is deferred; note it.

### Task 5: Tests

- [ ] `ios/Tests/SyncSchedulerTests.swift` - a stub `Syncable` that flips a flag;
  assert `syncAll()` calls each and that one throwing does not abort the rest
  (records `lastError`, continues).
- [ ] `ios/Tests/AppDatabaseMigrationTests.swift` - build `.inMemory` with two
  fake `SchemaMigration`s; assert both tables exist.

## Verify

```bash
cd ios && xcodegen generate
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

Existing Plan 11 tests (`RecipeMergeTests`, `RecipeSyncTests`) stay green.

## Self-Review

- `Syncable` + `SchemaMigration` are the only things Wave 2 needs; both are tiny
  and stable.
- `AppDatabase` refactor keeps Plan 11's default recipes migration so its tests
  do not regress (verify by running them).
- Scheduler continues past a single failure (parity with `SyncWorker` retry).
- Windows caveat: authored blind; Mac run is the real verify.
