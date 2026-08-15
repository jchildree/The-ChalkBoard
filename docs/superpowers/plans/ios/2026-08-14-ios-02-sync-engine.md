# Plan ios-02: Local store and offline sync engine

**Wave:** 2 (depends on ios-01)
**Consumes:** `ApiClient` + `TokenStore` (ios-01); `/v1/sync` (canonical:
`data/sync/SyncDtos.kt` + `internal/httpapi/sync_handlers.go`); merge semantics
from `data/sync/SyncRepository.kt` + `ItemMerge.kt`.
**Produces:** GRDB store; `PendingMutation` queue; CRDT merge (per-field
`updatedTs` last-writer-wins) + server `cursor`; a `SyncEngine` API every
feature consumes; the groceries channel as the working tracer.
**Owns exclusively:** `ios/Store/**`, `ios/Sync/**`.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Reproduce Android's offline-first sync on iOS: local writes queue as pending
mutations, a background sync pushes them and pulls merged server state using a
cursor, per-field timestamps resolve conflicts. Prove it on groceries.

## Architecture / tech stack

GRDB for the local store + a `pending_mutations` table + a per-channel
`sync_state(cursor)` row. `SyncEngine` runs on app foreground + a periodic task
(mirrors Android `SyncWorker`, 15 min). Merge is a pure function.

## Steps

- [ ] `ios/Store/Database.swift`: GRDB `DatabaseQueue`, migration registry.
- [ ] `ios/Store/Items.swift`: `ItemRecord` (grocery item with per-field `*_ts`
  fields matching `data/sync/ItemEntity.kt`), CRUD.
- [ ] `ios/Sync/PendingMutation.swift`: queue table + record/clear.
- [ ] `ios/Sync/Merge.swift`: pure `mergeItem(local, remote) -> ItemRecord`
  using `updatedTs` per field. Port `ItemMerge.kt` exactly.
- [ ] `ios/Sync/SyncDtos.swift`: Codable `SyncRequest`/`SyncResponse` matching
  `SyncDtos.kt` (since/cursor + items).
- [ ] `ios/Sync/SyncEngine.swift`: `sync()` pushes pending + cursor, applies
  merged response, advances cursor, clears caught-up mutations; `onLocalMutation`
  trigger + periodic `BGAppRefreshTask`.
- [ ] XCTest: `mergeItem` matches `ItemMergeTest.kt` cases (newer field wins,
  delete tombstone, tie-break); queue flush clears on cursor advance.

## Verify

```bash
cd ios && xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

Manual: create a grocery item offline, go online, confirm it appears in the Go
DB and a second device/simulator pulls it.

## Self-review

- `mergeItem` is pure and unit-tested against the Android test vectors.
- Cursor advances monotonically; mutations clear only when the server catches up.
- `SET`-style tombstones (`deleted` + `deletedTs`) round-trip.
- One channel only (groceries); features add their own channels reusing this
  pattern.
