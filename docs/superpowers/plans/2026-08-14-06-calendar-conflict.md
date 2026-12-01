# Plan 06: Calendar conflict resolution and appointment prep/docs

**Wave:** 3 (parallel with Plans 04, 05, 07)
**Consumes:** `WithHousehold(ctx)` RLS guard (Plan 02); existing calendar sync
and event data layer.
**Produces:** smart conflict auto-reschedule (higher-priority events bump
overlapping lower-priority ones, user-notified); appointment subtype with prep
notes and linked-document references.
**Owns exclusively:**
`android/app/src/main/java/org/greensidegaming/chalkboard/ui/calendar/**`,
`android/app/src/main/java/org/greensidegaming/chalkboard/data/calendar/conflict/**`,
`backend/internal/httpapi/calendar_conflict.go`,
`backend/db/migrations/00NN_appt_docs.sql`.

## Re-scope (2026-08-14, verified against code): MOSTLY DONE

Already built end-to-end: `CalendarEvent`/`CalendarDtos` carry `priority`,
`provider`, `driver`, `prepNotes` (+ ts); migration `0004_calendar.sql` has the
matching columns; backend calendar sync round-trips them (covered by
`calendar_sync_integration_test.go`); `data/calendar/ConflictResolver.kt` exists
and is unit-tested (`ConflictResolverTest.kt`).

Remaining gap: linked-document references only (`appointment_document` link
table + add/remove UI). Everything else in this plan is shipped. Either shrink
this plan to linked-docs or fold that into Plan 04 (inbox documents) and drop
this plan. Recommend: drop, track linked-docs as a Plan 04 follow-up.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report. Extend calendar sync via the `conflict/`
subpackage; do not rewrite the shared sync files.

## Goal

Detect overlapping events and auto-reschedule by priority with a visible
notice; add prep notes and linked-doc refs to appointments.

## Architecture / tech stack

Conflict detection runs on the client against the local event store; resolution
is a mutation synced normally. Appointment prep/docs are new nullable columns +
a link table to inbox documents.

## Steps

- [ ] Migration `00NN_appt_docs.sql`: add `prep_notes`, `priority` to the event
  table; `appointment_document` link table (event_id, document_ref). RLS per
  Plan 02.
- [ ] `calendar_conflict.go`: extend the calendar sync payload with priority and
  prep/doc fields; server-side validation. Wire any new sub-route.
- [ ] Android `data/calendar/conflict/`: overlap detection + priority-based
  reschedule producing standard calendar mutations; unit-testable pure function.
- [ ] Android `ui/calendar/`: conflict-resolution notice banner; appointment
  detail shows prep notes + linked documents with add/remove.
- [ ] Tests: Android unit test for the conflict resolver (overlap, equal
  priority no-op, chain reschedule); backend test for prep/doc round-trip + RLS.

## Verify

```bash
docker run --rm -v "$PWD/backend":/src -w /src golang:1.24-alpine \
  sh -c "go vet ./... && go build ./... && go test ./..."
cd android && ./gradlew :app:testDebugUnitTest
```

## Self-review

- Resolver is a pure function, fully unit-tested, deterministic on ties.
- Reschedules flow through the existing mutation/sync path, not a side channel.
- User always sees a notice when an event is moved.
- Linked docs reference inbox documents by ref, not copies.
