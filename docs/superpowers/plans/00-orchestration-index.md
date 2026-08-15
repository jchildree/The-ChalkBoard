# Chalkboard remaining-work orchestration index

Decomposition of all uncompleted Chalkboard work into wave-sized plans
(~100k execution tokens each). Source: prototype
`Family App Documentation Review/The Chalkboard v2.dc.html` and
`Chalkboard SDLC Plan.dc.html` (milestones M0-M13), plus user-scoped ops and
hardening work.

## Context

The `feat/recipes-randomizer-vacation` branch is essentially complete; most of
the Android app is shipped (home, calendar+tasks, cookbook+randomizer,
projects+vacations, inbox, chalky chat, health, auth) with a real Retrofit
client, offline sync (`SyncWorker` + CRDT merge + PendingMutation tables),
fonts, and design system. No prior formal plan docs existed. Remaining work is
per-milestone sub-features, backend/ops maturity, branch hardening, and the
iOS port.

## Budget bands (starting calibration)

- Tasks per plan: 4-8
- Bite-sized steps: 15-25
- Files created/modified: 6-10
- Full test-suite runs: 1-3
- New external surfaces (routes/screens/migrations): 1-4

Recalibrate after Wave 1 executes and record adjusted bands here.

## Collision rule (binding)

Before editing any file, run `git status <path>` and `git log -1 <path>` to
confirm no other plan's agent has an in-flight or uncommitted change to it. On
collision, stop and report rather than editing.

## Re-scope after Wave 1 (2026-08-14, verified against code)

The codebase is well ahead of the initial plan assumptions. Verified state per
plan:

- 04 OCR: draft/confirm inbox scaffold exists; gap = AI extraction + restock +
  endpoint.
- 05 allergen: per-recipe allergens exist; gap = household flags + filter +
  warnings/swaps.
- 06 calendar: DONE end-to-end (priority/provider/driver/prep fields + backend
  sync + `ConflictResolver`, all tested). Only linked-docs remain -> drop this
  plan, fold linked-docs into Plan 04.
- 07 health: workout generator + walk streak client shipped + tested; gap =
  backend persistence/sync only (or nothing if device-local by design).
- 08 kid requests: client entity/lane/statuses shipped; gap = backend endpoint
  + approve->grocery + sync only.
- 09 settings/RBAC/billing: near-full remaining; `users.role` (adult/kid) exists
  -> add `admin` to the CHECK, not a new table.
- 10 M12 polish: Chalky tips card shipped; gap = price memory + reminders banner.

Net effect: Wave 3 real work shrinks to 04 (full) + 05 (full) + 07 (backend);
06 drops. Wave 4 = 08 (backend) + 09 (full) + 10 (shrunk). Re-estimate budgets
before dispatch; 07/08 are now backend-only and may merge.

## Wave / plan table

| # | Slice | Wave | Owns (exclusive) | Consumes | Produces |
|---|-------|------|------------------|----------|----------|
| 01 | Harden + commit branch | 1 | `android/app/src/test/**`, `.gitignore`, `scripts/harness/**`, `.claude/skills/**` | shipped recipes/randomizer/vacation code | branch test coverage; committed harness+skills; GIFs gitignored |
| 02 | Backend RLS enforcement + test harness | 1 | `backend/db/migrations/00NN_rls_*.sql`, `backend/internal/httpapi/rls_*.go`, `backend/internal/.../rls_test.go` | one-household-per-row schema | `WithHousehold(ctx)` RLS guard; RLS integration-test harness |
| 03 | Ops maturity | 2 | `deploy/**`, `docker-compose*.yml`, `Caddyfile`, `scripts/backup/**` | RLS-tested backend (02) | nightly off-box pg_dump; TLS reverse proxy; one-command deploy |
| 04 | Inbox OCR + receipt->pantry restock | 3 | `backend/.../ocr_handler.go`, `00NN_ocr.sql`, `android/.../data/inbox/ocr/**`, `android/.../ui/inbox/ocr/**` | RLS guard (02); Anthropic client | `POST /v1/inbox/ocr`; OCR confirm screen; restock action |
| 05 | Allergen cross-filter + recipe warnings | 3 | `android/.../ui/cookbook/allergen/**`, `android/.../data/cookbook/allergen/**`, `backend/.../household_prefs_handler.go`, `00NN_allergens.sql` | RLS guard (02); cookbook sync | household allergen flags; recipe warning + swap UI |
| 06 | Calendar conflict + appointment prep/docs | 3 | `android/.../ui/calendar/**`, `android/.../data/calendar/conflict/**`, `backend/.../calendar_conflict.go`, `00NN_appt_docs.sql` | RLS guard (02); calendar sync | conflict auto-reschedule; prep notes + linked-doc refs |
| 07 | Health: workout generator + pet walks | 3 | `android/.../ui/health/**`, `android/.../data/health/**`, `backend/.../health_handler.go`, `00NN_health.sql` | RLS guard (02); steps sync | workout presets/swap; pet-walk streak tracker |
| 08 | Kid Requests approval lane | 4 | `backend/.../requests_handler.go`, `00NN_requests.sql`, `android/.../data/requests/**`, `android/.../ui/inbox/requests/**` | RLS guard (02); inbox (04) | `POST /v1/requests` + approve; kid-request lane |
| 09 (done) | Settings + RBAC + Plus/Billing | 4 | `android/.../ui/settings/**`, `backend/.../rbac.go`, `00NN_roles.sql` | RLS guard (02) | Admin/Adult/Kid roles; settings screen; Play Billing (device flow stubbed) |
| 10 (done) | M12 polish: price memory + reminders + Chalky tips | 4 | `android/.../ui/home/reminders/**`, `android/.../data/pricing/**`, `backend/.../price_history.go`, `00NN_prices.sql` | receipt OCR (04); calendar (06) | price memory; reminders banner; Chalky tips card |
| 11 | iOS foundation | 5 | `ios/**` | all `/v1/*` contracts; prototype tokens | iOS shell; GRDB+sync mirror; auth screens |
| 12+ | iOS feature screens | 6 | `ios/.../Features/<screen>/**` | iOS foundation (11); backend contracts | SwiftUI mirrors of shipped Android screens |

## Seam map (stitch checklist)

- 02 -> 04/05/06/07/08/09/10: every feature handler wraps `WithHousehold(ctx)`.
- 02 -> 03: ops deploy runs 02's RLS migrations in order.
- 04 -> 10: price memory reads receipt line-items from OCR (04).
- 04 -> 08: Kid Requests shares `ui/inbox`; 08 is a later wave to avoid collision.
- 06 -> 10: reminders banner surfaces calendar/warranty items from 06.
- 11 -> 12+: iOS foundation exports GRDB store + sync engine + theme; each
  `/v1/*` contract consumed by iOS matches the Android-consumed shape exactly.

## File-ownership disjointness

- Wave 1 (01, 02): android tests + repo config vs backend RLS. Disjoint.
- Wave 3 (04-07): inbox/ocr vs cookbook/allergen vs calendar vs health. Disjoint.
- Wave 4 (08-10): inbox/requests vs settings vs home/pricing. Disjoint.
- Wave 6 (12+): one screen dir per plan. Disjoint.

## iOS caveat

M13 iOS is a whole sub-project. The coarse rows 11-12+ above are superseded by a
dedicated iOS wave plan: `docs/superpowers/plans/ios/00-ios-orchestration-index.md`
(9 plans, 4 waves: shell/auth -> sync engine -> feature screens -> home).
Execute on a Mac (Xcode required).

## Execution

Subagent-driven-development: one subagent per plan, dispatched in parallel
within each wave, reviewed at wave boundaries. Run `stitch` on adjacent plan
pairs after each wave.
