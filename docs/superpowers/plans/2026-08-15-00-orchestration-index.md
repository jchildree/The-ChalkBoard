# Orchestration index: 2026-08-15 feature batch

Six user-requested changes decomposed into three wave-sized plans. This index
is separate from the earlier `00-orchestration-index.md` (which covers the
prior remaining-work decomposition). Plan numbers continue that sequence
(12-14).

## Scope mapping (request -> plan)

- Home six quick buttons work -> Plan 12
- Chalky selection + Settings in Home top bar -> Plan 12
- Extra-bold font for all non-navigation text -> Plan 12
- Cookbook recipes get executable cooking steps -> Plan 13
- Add peanut to allergy list, remove none -> Plan 13
- Rename Pet walks to Walks + GPS sync -> Plan 14

## Wave / plan table

| # | Slice | Wave | Owns (exclusive) | Consumes | Produces | Status |
|---|-------|------|------------------|----------|----------|--------|
| 12 | Home actions + top-bar + type | 1 | `ui/home/**`, `ui/AppShell.kt`, `ui/theme/Type.kt` | existing nav routes; `MaterialTheme.typography` | six wired quick buttons; Chalky top-bar control; ExtraBold body/label type; nav-only label style | not-started |
| 13 | Recipe steps + allergen list | 1 | `data/cookbook/**`, `ui/cookbook/**`, `data/ChalkboardDatabase.kt`, `backend/internal/recipes/**`, `backend/internal/httpapi/recipes_handlers.go`, `backend/db/migrations/0016_recipe_steps.sql` | `RecipeEntity`; recipe sync DTO; `allAllergens()` | `RecipeEntity.steps`; cook-mode UI; steps in sync; canonical allergens (peanut in, none out) | not-started |
| 14 | Walks rename + GPS | 1 | `data/health/**`, `ui/health/**`, `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml` | `WalkEntry`; `logWalk`; walk sync | "Walks" label; `WalkGpsTracker`; GPS Start/Stop logging; location permission + dependency | not-started |

## Collision rule (binding)

Before editing any file, run `git status <path>` and `git log -1 <path>` to
confirm no other plan's agent has an in-flight or uncommitted change to it. On
collision, stop and report rather than editing.

## Budget bands (this codebase, calibrated from prior waves)

- Tasks per plan: 4-8
- Bite-sized steps: 15-25
- Files created/modified: 6-10 (Plan 13 sits at the top; single recipe domain,
  splitting would collide on cookbook UI files)
- Full test-suite runs: 1-3
- New external surfaces: 1-4 (Plan 13: 1 migration + cook UI; Plan 14: 1
  permission + GPS capture)

## File-ownership disjointness (all three run in one parallel wave)

- Plan 12: `ui/home`, `ui/AppShell.kt`, `ui/theme/Type.kt`.
- Plan 13: `data/cookbook`, `ui/cookbook`, `data/ChalkboardDatabase.kt`,
  `backend/internal/recipes`, one migration.
- Plan 14: `data/health`, `ui/health`, `AndroidManifest.xml`, gradle files.

No file appears in more than one plan. Cook mode is in-screen state in
`CookbookScreen` (no `AppShell` route) specifically so Plan 13 never touches
`AppShell.kt` (owned by Plan 12). Verified disjoint.

## Seam map (stitch checklist)

The three plans are independent features with no direct inter-plan code
contract, so the seams are shared-infrastructure boundaries rather than
Consumes/Produces handoffs:

- 12 <-> 13/14: `Type.kt` ExtraBold change is consumed visually by every screen
  including new cook-mode and Walks UI; new `Text` uses `MaterialTheme.typography`
  so it inherits the weight with no code change. Stitch check: cook-mode and
  Walks text render ExtraBold; bottom-nav labels stay lighter.
- 13 internal seam: Room `steps` column -> sync DTO -> backend `steps` column.
  Stitch check: a recipe saved with steps round-trips through
  `/v1/recipes` sync and reloads with steps intact.
- 14 internal seam: `WalkGpsTracker.stop()` miles -> `logWalk` insert -> walk
  sync. Stitch check: a GPS-logged walk reaches `/v1/health/logs/sync`.
- Cross-plan DB safety: only Plan 13 bumps `ChalkboardDatabase` version; Plan
  14 adds no entity, so no version collision.

## Execution

Subagent-driven-development: one subagent per plan, all three dispatched in
parallel (single wave, disjoint files), reviewed at the wave boundary. After
the wave, run `stitch` on the internal seams above (12->13, 12->14, and each
plan's internal round-trip).
