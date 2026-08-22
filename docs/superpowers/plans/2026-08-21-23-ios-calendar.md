# Plan 23: iOS Calendar events + tasks

**Wave:** 2 (parallel with Plans 21, 22, 24-26)
**Consumes:** shared components (Plan 19); `Syncable` + `SchemaMigration`
(Plan 20).
**Produces:** `CalendarScreen` + VMs; `CalendarEvent`/`Task` GRDB stores +
`CalendarSyncRepository: Syncable`; `resolveConflicts` port. `CalendarEvent`
store is consumed by Shopping (27) + Home (28) + Chalky (29).
**Owns exclusively:** `ios/Features/Calendar/**`.

## Goal

Month grid + agenda with type accenting (appointment/priority/meal); event detail
(provider/driver/prep); add-event form with conflict auto-shift; a Tasks segment
(personal tasks + low-stock reminders). Events sync via `/v1/calendar/sync`.

## Reference (mirror these)

- `android/.../ui/calendar/CalendarScreen.kt:84-178`, `CalendarViewModel.kt:23-105`,
  `TasksSegment.kt`, `TasksViewModel.kt`.
- `android/.../data/calendar/ConflictResolver.kt:18-43` (`resolveConflicts`).
- `android/.../data/calendar/CalendarDtos.kt` (28-field event DTO, per-field ts).

## Tasks

### Task 1: Entity + migration + DTO

- [ ] `ios/Features/Calendar/CalendarStores.swift` - GRDB `CalendarEvent` (mirror
  the 28 fields incl. per-field `*Ts`, `source`, `externalId`, `rowVersion`) +
  `TaskItem` (id,title,done,tag,updatedTs...) + pending/sync-state records.
- [ ] `CalendarSchema.swift` migration: `calendar_events`, `tasks`,
  `calendar_pending_mutations`, `calendar_sync_state`.
- [ ] `CalendarDtos.swift` - `CalendarEventDto`, `CalendarSyncRequest/Response`.

### Task 2: Conflict resolver port

- [ ] `ConflictResolver.swift` - `resolveConflicts(existing:[CalendarEvent],
  added:CalendarEvent) -> [CalendarEvent]` cascading push of lower-priority
  overlaps, deterministic (startsAt,id) sort, `autoShifted` flag. Pure. Unit test
  mirroring Android cases.

### Task 3: Sync repo

- [ ] `CalendarSyncRepository.swift: Syncable` - cursor + pending + LWW. Note:
  Android calendar uses per-field timestamps; for iOS parity keep whole-row
  `updatedTs` unless the server rejects - flag as a stitch risk vs Android
  per-field merge (document in the plan seam, verify against backend).

### Task 4: Screens

- [ ] `CalendarViewModel.swift` + `TasksViewModel.swift` (seed 4 tasks first run).
- [ ] `CalendarScreen.swift` - segmented control (Calendar / Tasks), `MonthGrid`,
  `DayCell`, `Agenda`, `EventRow`, `AppointmentDetail`, `AddEventForm`; Google
  sync row inert placeholder (parity).

### Task 5: Tests

- [ ] `ios/Tests/CalendarTests.swift` - `resolveConflicts` cascade cases;
  `CalendarSyncRepository` ack/stale (in-memory DB + stub).

## Verify

```bash
cd ios && xcodegen generate
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-Review

- `resolveConflicts` output equals Android on shared inputs (unit-tested).
- Merge strategy documented: whole-row LWW vs Android per-field is a known seam
  to verify against the live `/v1/calendar/sync` before marking done.
- `CalendarEvent` read API is public (Shopping/Home/Chalky consume it).
- Windows caveat: authored blind; Mac run is the real verify.
