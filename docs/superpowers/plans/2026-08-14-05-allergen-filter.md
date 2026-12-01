# Plan 05: Allergen cross-filter and recipe warnings

**Wave:** 3 (parallel with Plans 04, 06, 07)
**Consumes:** `WithHousehold(ctx)` RLS guard (Plan 02); existing cookbook sync
and recipe data layer.
**Produces:** household allergen/dietary flags; recipe-list allergen filter
chips; in-recipe warnings with safe-substitute suggestions.
**Owns exclusively:**
`android/app/src/main/java/org/greensidegaming/chalkboard/ui/cookbook/allergen/**`,
`android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/allergen/**`,
`backend/internal/httpapi/household_prefs_handler.go`,
`backend/db/migrations/00NN_allergens.sql`.

## Re-scope (2026-08-14, verified against code)

Already built: per-recipe allergens (`data/cookbook/Recipe.kt` -- `allergens:
List<String>`, seeded in `CookbookViewModel`). Not built: household allergen
flags, cross-filter, in-recipe warnings + swaps. Scope narrows to household
prefs + filter chips + warning/swap UI; recipe-side allergen data already
exists and is consumed, not created.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report. Do not edit shared cookbook sync files owned by the
merged branch; add allergen logic in the `allergen/` subpackages.

## Goal

Store household allergens, filter recipes by them, and warn (with swaps) when a
recipe contains a flagged allergen.

## Architecture / tech stack

Backend stores allergen flags per household; ingredients tagged with allergen
categories. Android filters the recipe list client-side against household flags
and renders warnings on the detail screen.

## Steps

- [ ] Migration `00NN_allergens.sql`: `household_allergen` (household_id,
  allergen) and `ingredient_allergen` (ingredient_ref, allergen). RLS per Plan
  02.
- [ ] `household_prefs_handler.go`: GET/PUT household allergen flags via
  `WithHousehold`; extend the recipe sync payload to include ingredient allergen
  tags. Wire routes.
- [ ] Android `data/cookbook/allergen/`: DTOs + repository for household flags;
  local join of recipe ingredients to allergen tags.
- [ ] Android `ui/cookbook/allergen/`: filter chips on the recipe list;
  warning banner + suggested-swap row on recipe detail.
- [ ] Tests: backend prefs handler test (RLS + round-trip); Android unit test
  for the recipe-vs-household allergen match and swap selection.

## Verify

```bash
docker run --rm -v "$PWD/backend":/src -w /src golang:1.24-alpine \
  sh -c "go vet ./... && go build ./... && go test ./..."
cd android && ./gradlew :app:testDebugUnitTest
```

## Self-review

- Allergen match is deterministic and unit-tested.
- Filter never hides a recipe without surfacing why (chip state visible).
- Warnings degrade gracefully when ingredients lack allergen tags.
- Handler wraps `WithHousehold`.
