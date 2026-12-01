# Plan 08: Kid Requests approval lane

**Wave:** 4 (parallel with Plans 09, 10)
**Consumes:** `WithHousehold(ctx)` RLS guard (Plan 02); inbox screen scaffold
from Plan 04 (04 is a prior wave, so `ui/inbox` is settled before this runs).
**Produces:** `POST /v1/requests` + approve/deny; kid-request lane in the inbox
grocery segment.
**Owns exclusively:** `backend/internal/httpapi/requests_handler.go`,
`backend/db/migrations/00NN_requests.sql`,
`android/app/src/main/java/org/greensidegaming/chalkboard/data/requests/**`,
`android/app/src/main/java/org/greensidegaming/chalkboard/ui/inbox/requests/**`.

## Re-scope (2026-08-14, verified against code): CLIENT DONE, BACKEND GAP

Already built: `data/inbox/Request.kt` (`RequestEntity`, `kid_requests` table,
`RequestStatus{PENDING,APPROVED,DECLINED}`, `observeByStatus`), inbox request
lane in `ui/inbox` + `InboxViewModel`. No backend `/v1/requests` route exists.

Remaining gap: backend endpoint (create + approve/deny), approve->grocery-item
wiring, and sync (pending-mutation + cursor) so requests round-trip. Scope
narrows to the backend + sync slice; the Android lane and entity are shipped.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. Plan
04 owns `ui/inbox/ocr`; this plan confines itself to `ui/inbox/requests`. On
collision, stop and report.

## Goal

Let kids submit purchase/grocery requests that a parent approves or denies;
approved requests flow onto the grocery list.

## Architecture / tech stack

New request entity synced via the standard mutation path. RBAC gate on approval
(consumes roles from Plan 09 if available; otherwise gate on a simple
adult/admin flag and reconcile at Wave 4 review).

## Steps

- [ ] Migration `00NN_requests.sql`: `kid_request` (household_id, requester,
  item, note, status, decided_by, decided_ts). RLS per Plan 02.
- [ ] `requests_handler.go`: `POST /v1/requests` (create), approve/deny
  transitions via `WithHousehold`; approved request appends a grocery item. Wire
  routes.
- [ ] Android `data/requests/`: DTOs + repository + pending-mutation entity
  mirroring the existing sync pattern.
- [ ] Android `ui/inbox/requests/`: request lane showing pending items with
  parent approve/deny; kid-side submit form.
- [ ] Tests: backend transition test (create -> approve -> grocery item
  appears; deny -> no item) + RLS; Android unit test for lane state reducer.

## Verify

```bash
docker run --rm -v "$PWD/backend":/src -w /src golang:1.24-alpine \
  sh -c "go vet ./... && go build ./... && go test ./..."
cd android && ./gradlew :app:testDebugUnitTest
```

## Self-review

- Approval gated by role/flag; kids cannot approve their own requests.
- Approved request creates exactly one grocery item (idempotent on re-sync).
- Follows the existing pending-mutation sync pattern, no bespoke sync.
- Handler wraps `WithHousehold`.
