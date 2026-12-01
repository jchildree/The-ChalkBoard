# Plan 09: Settings, RBAC, and Chalkboard Plus billing

**Wave:** 4 (parallel with Plans 08, 10)
**Consumes:** `WithHousehold(ctx)` RLS guard (Plan 02).
**Produces:** Admin/Adult/Kid roles enforced server-side; settings screen
(family members, preferences, privacy); Chalkboard Plus entitlement via Play
Billing.
**Owns exclusively:**
`android/app/src/main/java/org/greensidegaming/chalkboard/ui/settings/**`,
`backend/internal/httpapi/rbac.go`,
`backend/db/migrations/00NN_roles.sql`.

## Re-scope (2026-08-14, verified against code)

Already built: `users.role` column exists in schema with CHECK
`role IN ('adult','kid')` (0001/0002). No `admin` role, no settings screen, no
`RequireRole` guard, no Play Billing. This plan is the largest remaining Android
slice and stays near-full.

Adjust: migration adds `admin` to the role CHECK (not a new roles table) and the
`entitlement` table; do not recreate the role column. Everything else in the
plan stands.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Roles, a settings surface, and a paid entitlement.

## Architecture / tech stack

Roles stored per household member; a middleware/guard checks role on gated
routes. Play Billing on Android verifies purchases; the backend records
entitlement state.

## Steps

- [ ] Migration `00NN_roles.sql`: `member_role` (household_id, member,
  role enum admin/adult/kid); `entitlement` (household_id, plan, status,
  updated_ts). RLS per Plan 02.
- [ ] `rbac.go`: `RequireRole(min)` guard composed with `WithHousehold`; apply
  to admin/adult-only routes. Endpoint to record/verify a Play Billing purchase.
- [ ] Android `ui/settings/`: family member list with role display/edit
  (admin-only), preferences (Chalky tips toggle, dietary flags entry point),
  privacy info, Plus subscription card.
- [ ] Play Billing integration: purchase flow, acknowledge, send receipt token
  to backend for verification.
- [ ] Tests: backend `RequireRole` test (kid blocked, admin allowed) + RLS;
  Android unit test for settings state and entitlement gating.

## Verify

```bash
docker run --rm -v "$PWD/backend":/src -w /src golang:1.24-alpine \
  sh -c "go vet ./... && go build ./... && go test ./..."
cd android && ./gradlew :app:testDebugUnitTest
```

## Self-review

- Role checks enforced server-side, not only hidden in UI.
- Purchase verified server-side against the Play receipt, not trusted from the
  client.
- Default role assignment is least-privilege.
- Guard composes with `WithHousehold`; no route bypasses isolation.
