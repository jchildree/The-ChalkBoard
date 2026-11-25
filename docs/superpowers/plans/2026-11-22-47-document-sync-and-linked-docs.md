# Plan 47: Inbox documents sync and linked documents on appointments

**Wave:** standalone
**Consumes:** `WithHousehold(ctx)` RLS guard; the sync pattern shipped for Kid Requests
(`backend/internal/httpapi/requests_handlers.go`, `backend/db/migrations/0011_requests.sql`,
`android/.../data/inbox/RequestSync.kt`, `data/sync/SyncRepository.kt`); the calendar sync entity
(`backend/internal/syncengine/calendar.go`, `data/calendar/**`).
**Produces:** `POST /v1/documents/sync`; documents visible on every household device; appointments that
link to documents by id, with add and remove in the appointment detail.
**Owns exclusively:** `backend/db/migrations/0029_documents.sql`, `backend/db/migrations/0030_event_documents.sql`,
`backend/internal/httpapi/documents_handlers.go`, `backend/internal/documents/**`,
`android/.../data/inbox/DocumentSync.kt`, `android/.../ui/calendar/LinkedDocs.kt`.
**Edits (shared, small):** `ChalkboardDatabase.kt` (version + migration), `SyncRepository.kt`, `CalendarEvent.kt`,
`CalendarDtos.kt`, `CalendarMerge.kt`, `syncengine/calendar.go`, `CalendarScreen.kt`.

## Re-scope (2026-11-22, verified against code)

Plan 06 dropped linked docs and said to track them as a Plan 04 follow-up. Checked now:

- `PaperEntity` (`data/inbox/Paper.kt`: id, kind, status, title, capturedAt) lives only in the device's Room
  database. There is no backend documents table and no sync, so a document captured on one phone is invisible on
  every other family device.
- `calendar_events` already carries `prep_notes` and the appointment fields; only the document links are missing.

Linking an appointment to a local-only document would break across devices, so documents must sync first. This plan
does both, in that order.

## Out of scope

- Storing scanned images or file bytes. Documents stay metadata (title, kind, status, captured time), as they are
  today. File storage is a separate decision (disk, object store, size limits, backup) and gets its own plan.
- Receipt documents feeding the pantry (Plan 04, shipped).
- iOS. It reuses the same API after Android settles.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. `CalendarScreen.kt` and `ui/inbox/**` are
active areas; on collision stop and report.

## Design

- Documents sync like Kid Requests: per-field last-write-wins on `*_ts` stamps, a monotonic `row_version` cursor,
  soft delete via `deleted`, household-scoped with row-level security.
- Appointments reference documents by id: new column `document_ids text NOT NULL DEFAULT '[]'` (JSON array of uuid
  strings) with `document_ids_ts`. The merge is whole-field last-write-wins like the other calendar fields; two
  devices editing the list at once keep the later edit. Known ceiling, upgrade path is a join table with per-link
  stamps if conflicts matter.
- A link to a deleted or missing document is dropped at display time, never shown as an error.

## Tasks

### A. Backend: documents sync

- [x] Migration `0029_documents.sql`: `documents` table (id, household_id, kind, status, title, captured_at, each
  mutable field with `*_ts`, `deleted`, `deleted_ts`, `row_version` sequence), RLS policy and household index,
  mirroring `0011_requests.sql`.
- [x] `internal/documents` store and `documents_handlers.go`: `POST /v1/documents/sync` (push changed rows, pull since
  cursor), same request and response shape as `/v1/requests/sync`. Wire the route in the router.
- [x] Integration tests (`documents_sync_integration_test.go`): round trip, per-field LWW merge, soft delete, and a
  cross-household read that returns nothing (RLS).

### B. Android: documents sync

- [x] Add `updatedTs`/`deleted` to `PaperEntity` and a Room migration; add pending-mutation and sync-state entities and
  DAOs in `DocumentSync.kt`, copying the `RequestSync.kt` pattern.
- [x] Register the entity and DAOs in `ChalkboardDatabase.kt` (bump the version, add the migration, extend the schema
  export check if one exists).
- [x] Wire documents into `SyncRepository.kt` (enqueue on capture, confirm and delete; push and pull on the existing
  schedule). Map DTOs with the existing converters.
- [x] Unit tests: merge policy (newer stamp wins per field), delete tombstone, pending queue drains on success.

### C. Linked documents on appointments

- [x] Migration `0030_event_documents.sql`: add `document_ids` and `document_ids_ts` to `calendar_events`.
- [x] `syncengine/calendar.go`: accept and merge the new field with the same per-field rule; extend its test.
- [x] Android: add `documentIds` to `CalendarEvent` and `CalendarDtos`, merge in `CalendarMerge.kt`, and a Room
  migration for the new column.
- [x] `LinkedDocs.kt` plus the appointment detail in `CalendarScreen.kt`: show linked documents (title and kind), an
  "Add document" picker over confirmed inbox documents, and remove. Drop links whose document is missing.
- [x] Unit test: merge keeps the later `document_ids` edit; display drops dangling ids.

## Verification

- `go vet ./...` and `go test -count=1 ./...` with `TEST_DATABASE_URL` set (integration tests must run, not skip).
- `.\gradlew.bat :app:testDebugUnitTest` and `:app:assembleDebug`.
- Run on the emulator against the Docker stack: capture a document on a first session, confirm it appears after a
  fresh login or a second emulator, link it to an appointment, remove it, and check the link disappears when the
  document is deleted.
- Record anything not exercised (second device, real camera capture) in the PR.

## Seam contracts

- `/v1/documents/sync` mirrors `/v1/requests/sync`; any divergence is documented in the handler comment.
- `document_ids` is a JSON array of uuid strings in both the DB and the DTO; an empty array is the default.
- Existing events and documents migrate with empty values and stamp 0, so older clients keep working.

## Risks

- Room migration mistakes lose local data: test the migration against a seeded database before merging.
- Whole-field LWW on `document_ids` can drop a concurrent link. Accepted for a household-sized dataset; revisit with a
  join table if it shows up in practice.
