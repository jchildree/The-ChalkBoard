# Orchestration index: 2026-08-16 Cooklang cookbook system

Cooklang adopted as the authoritative recipe format across backend and Android:
full canonical parser (server-side), best-effort backfill of legacy recipes,
view-time serving scaler, and an aisle-grouped shopping list fed by both the
calendar and ad-hoc recipe selection. Four wave-sized plans (15-18), continuing
the sequence after the 2026-08-15 batch (12-14). iOS port deferred.

## Decisions (from interrogation)

- Scope: full canonical parser + view-time scaling + shopping list.
- Parser home: backend Go, authoritative (clients receive pre-parsed JSON).
  Vendor `github.com/aquilax/cooklang-go` (MIT), do not hand-roll.
- Legacy recipes: best-effort synthesize `cook_source` from existing
  ingredients/steps text; precise recipes re-authored by hand.
- Platforms this batch: backend Go + Android. iOS later.
- Shopping list: both calendar-range and ad-hoc, aisle.conf grouping.
- Scaling: view-time only, nothing persisted; shopping uses the chosen scale.

## Scope mapping (request -> plan)

- Cooklang parse + storage + legacy backfill (backend) -> Plan 15
- Shopping aggregation + aisle config (backend) -> Plan 16
- Android structured render + view-time scaler + Cooklang editor -> Plan 17
- Android shopping-list UI (calendar + ad-hoc) + pantry cross-out -> Plan 18

## Wave / plan table

| # | Slice | Wave | Owns (exclusive) | Consumes | Produces | Status |
|---|-------|------|------------------|----------|----------|--------|
| 15 | Cooklang parser + cook_source + backfill | 1 | `backend/internal/recipes/**`, `httpapi/recipes_handlers.go`, `migrations/0017_recipe_cook_source.sql`, `go.mod`, `go.sum` | `recipes.Recipe` sync model; `recipes` table | `cook_source` column; `cooklang.Parse`; `ParsedRecipe` JSON on sync; legacy backfill | not-started |
| 16 | Shopping aggregate + aisle config | 2 | `backend/internal/shopping/**`, `httpapi/shopping_handlers.go`, `migrations/0018_household_aisles.sql`, (routes in `server.go`) | `recipes.Parse`/`ParsedRecipe` (P15) | `POST /v1/shopping/aggregate`; `GET/PUT /v1/shopping/aisles`; `household_aisles` | not-started |
| 17 | Android structured render + scaler + editor | 2 | `data/cookbook/**`, `ui/cookbook/**`, `data/ChalkboardDatabase.kt`, `test/.../cookbook/**` | `cook_source` + `parsed` JSON (P15) | `RecipeEntity.cookSource`; `ParsedRecipeDto`; `scaleParsed`; structured render + servings stepper + Cooklang editor | not-started |
| 18 | Android shopping-list UI | 3 | `ui/shopping/**`, `data/shopping/**`, `data/remote/ChalkboardApi.kt`, `test/.../shopping/**` | shopping endpoints (P16); `cookSource`/`ParsedRecipeDto`/`scaleParsed` (P17); `CalendarEvent`, `Pantry`, `pantryMatch` | `ShoppingScreen` + `ShoppingViewModel`; shopping API; pantry cross-out | not-started |

## Collision rule (binding)

Before editing any file, run `git status <path>` and `git log -1 <path>` to
confirm no other plan's agent has an in-flight or uncommitted change to it. On
collision, stop and report rather than editing.

## Budget bands (this codebase, calibrated from prior waves)

- Tasks per plan: 4-8
- Bite-sized steps: 15-25
- Files created/modified: 6-10 (Plans 15 and 17 sit at the top; single-domain,
  splitting would collide on `store.go` / cookbook UI files)
- Full test-suite runs: 1-3
- New external surfaces: 1-4 (P15: 1 migration + 1 dep; P16: 1 migration + 3
  routes; P17: 1 editor + 1 migration-equivalent DB bump; P18: 1 screen)

## File-ownership disjointness

- Wave 1: Plan 15 alone (backend recipes + parser).
- Wave 2: Plan 16 (backend `shopping/**` + `server.go` routes) and Plan 17
  (android `cookbook/**`, `ChalkboardDatabase.kt`). Backend vs Android -- no
  shared file. `server.go` is edited only by Plan 16 within the wave.
- Wave 3: Plan 18 (android `shopping/**`, `ChalkboardApi.kt`). Plan 17 is
  committed; Plan 18 reads its model but writes none of its files.

No file appears in more than one same-wave plan. Only Plan 17 bumps
`ChalkboardDatabase` version; Plan 18 adds no entity. Verified disjoint.

## Seam map (stitch checklist)

- 15 -> 16: `recipes.Parse(cook_source) -> ParsedRecipe.Ingredients`. Stitch
  check: aggregate endpoint sums the same quantities the parser emits for a known
  `cook_source`.
- 15 -> 17: `cook_source` column + `parsed` JSON shape
  (`ingredients/cookware/timers/steps/metadata/servings`). Stitch check: a recipe
  pushed with `cook_source` returns `parsed` and the Android detail renders it;
  field names/types match `ParsedRecipeDto` exactly.
- 15 internal: legacy backfill. Stitch check: a recipe with empty `cook_source`
  and non-empty `ingredients` comes back with synthesized `cook_source` and
  non-empty `parsed.ingredients`.
- 16 -> 18: `POST /v1/shopping/aggregate` request/response shape and
  `GET/PUT /v1/shopping/aisles`. Stitch check: `AggregateRequest`/`AggregateResponse`
  `@SerialName`s match the Go JSON tags; a two-recipe scaled request renders
  aisle-grouped on Android.
- 17 -> 18: `scaleParsed` + chosen scale feeds the aggregate `scale` param;
  `RecipeDao` recipe list feeds ad-hoc multiselect. Stitch check: scale chosen in
  UI equals the scale sent to the server; server sum matches.
- Cross-plan DB safety: Plan 17 is the only `ChalkboardDatabase` version bump;
  Plan 15/16 backend migrations are numbered 0017/0018 (no gap, no clash with
  existing 0016).

## Execution

Subagent-driven-development.

1. Wave 1: dispatch Plan 15 alone. Review; commit. Verify `parsed` JSON present.
2. Wave 2: dispatch Plans 16 and 17 in parallel (backend vs Android, disjoint).
   Review at the boundary; commit.
3. Wave 3: dispatch Plan 18. Review; commit.

After each wave run `stitch` on the seams above (15->16, 15->17 at the wave-2
boundary; 16->18, 17->18 after wave 3), plus Plan 15's internal backfill seam.
