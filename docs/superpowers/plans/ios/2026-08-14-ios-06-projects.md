# Plan ios-06: Projects and vacations

**Wave:** 3 (parallel with ios-03..05, ios-07, ios-08)
**Consumes:** `SyncEngine` (ios-02); `/v1/projects/sync` (canonical:
`data/projects/ProjectDtos.kt` + `projects_handlers.go`).
**Produces:** projects with steps and supply items; vacation subtype (itinerary,
packing, date range, trip budget).
**Owns exclusively:** `ios/Features/Projects/**`.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Mirror the Android projects screen: multi-step checklist, budget, supply items,
and the vacation subtype rendering.

## Steps

- [ ] GRDB tables `projects`, `project_steps`, `project_supply_items` (mirror
  `data/projects/*.kt`) + a 3-entity projects sync channel via `SyncEngine`
  (`ProjectDtos.swift` matching `ProjectDtos.kt`, including `kind`/`start_date`/
  `end_date`).
- [ ] Pure `dateRange`/`formatDate` port + XCTest against
  `ProjectDateRangeTest.kt`.
- [ ] `ProjectsView`: project vs vacation labels/sections (itinerary, packing,
  trip budget), add step/supply, progress.
- [ ] XCTest for date range + sync round-trip of the three entities.

## Verify

```bash
cd ios && xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-review

- All three project entities sync via one channel with independent cursors.
- Vacation fields (`kind`, dates) field-match the Go handler.
- `dateRange` pure + unit-tested against the Android vectors.
