# Plan 24: iOS Projects (projects / steps / supplies)

**Wave:** 2 (parallel with Plans 21-23, 25, 26)
**Consumes:** shared components (Plan 19); `Syncable` + `SchemaMigration`
(Plan 20).
**Produces:** `ProjectsScreen` + VM; `Project`/`ProjectStep`/`ProjectSupplyItem`
GRDB stores + `ProjectSyncRepository: Syncable` (one endpoint, three collections).
Project stores consumed by Home (28) + Chalky (29).
**Owns exclusively:** `ios/Features/Projects/**`.

## Goal

Multi-project switcher; header (progress bar, budget, vacation date range);
STEPS/ITINERARY list with done toggle; SUPPLIES/PACKING list with "add to
groceries"; new-project form (project vs vacation). Sync via `/v1/projects/sync`
(one request carries projects + steps + supplies).

## Reference (mirror these)

- `android/.../ui/projects/ProjectsScreen.kt:48-380`, `ProjectsViewModel.kt:32-159`.
- `android/.../data/projects/ProjectDtos.kt:6-59` (three-collection sync).

## Tasks

### Task 1: Entities + migration + DTOs

- [ ] `ios/Features/Projects/ProjectStores.swift` - GRDB `Project`
  (id,name,budgetSpentCents,budgetTotalCents,kind,startDate?,endDate?,updatedTs,
  deleted,rowVersion), `ProjectStep` (id,projectId,name,note,done,orderIdx,...),
  `ProjectSupplyItem` (id,projectId,name,quantity,groceryItemId?,...) + one
  pending-mutation table keyed `(entityType,entityId)` + one sync-state row.
- [ ] `ProjectsSchema.swift` migration for all four tables.
- [ ] `ProjectDtos.swift` - `ProjectDto`, `ProjectStepDto`, `ProjectSupplyItemDto`,
  `ProjectSyncRequest(since,projects,steps,supplies)`, `ProjectSyncResponse`.

### Task 2: Sync repo

- [ ] `ProjectSyncRepository.swift: Syncable` - one round-trip pushes all three
  collections' pending rows; response merges each by whole-row `updatedTs` LWW;
  composite-key pending queue (mirror Android `ProjectPendingMutationEntity`).

### Task 3: Screen + VM

- [ ] `ProjectsViewModel.swift` - observe three stores; selected-project state;
  seed 1 project + 1 vacation first run; `toggleStep`, `addStep`, `addSupply`,
  `pushSupplyToGrocery` (creates grocery item, sets `groceryItemId`),
  `createProject`.
- [ ] `ProjectsScreen.swift` - switcher chips, header card, step rows, supply
  rows, add rows, new-project form; `formatDate`/`dateRange`/`dollars` helpers
  (port from Android `ProjectsScreen.kt:406-427`).

### Task 4: Tests

- [ ] `ios/Tests/ProjectsTests.swift` - `ProjectSyncRepository` round-trip across
  the three collections (in-memory DB + stub); progress + budget formatting.

## Verify

```bash
cd ios && xcodegen generate
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-Review

- Single sync repo handles all three collections (matches the one Go endpoint).
- Composite-key pending queue mirrors Android; ack clears per-entity.
- `pushSupplyToGrocery` seam to the grocery/items store noted for Plan 30 wiring
  (Home owns the grocery list read).
- Windows caveat: authored blind; Mac run is the real verify.
