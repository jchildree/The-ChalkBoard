# Plan ios-05: Calendar and tasks

**Wave:** 3 (parallel with ios-03, ios-04, ios-06..08)
**Consumes:** `SyncEngine` (ios-02); `/v1/calendar/sync` (canonical:
`data/calendar/CalendarDtos.kt` + calendar handler); conflict logic from
`data/calendar/ConflictResolver.kt`.
**Produces:** month grid + agenda; tasks segment; conflict auto-resolve;
appointment fields (priority/provider/driver/prep notes).
**Owns exclusively:** `ios/Features/Calendar/**`.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Mirror the Android calendar: month view, agenda, tasks segment, priority-based
conflict resolution, appointment detail fields.

## Steps

- [ ] GRDB `calendar_events` table (all fields + `*_ts` from
  `CalendarEvent.kt`) + calendar sync channel via `SyncEngine`
  (`CalendarDtos.swift` matching `CalendarDtos.kt`).
- [ ] Pure ports + XCTest: `CalendarMerge` and `ConflictResolver` against
  `ConflictResolverTest.kt`.
- [ ] `CalendarView` (month grid + agenda), `TasksSegment`, appointment detail
  (provider/driver/prep notes), conflict-resolution notice.
- [ ] XCTest for the conflict resolver and merge.

## Verify

```bash
cd ios && xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-review

- Event DTO field-matches the Go handler including `*_ts` timestamps.
- Conflict resolver pure + unit-tested; reschedules flow through `SyncEngine`.
- Google Calendar read-only sync is a follow-up (mirror the Android poller
  later); not in this plan.
