# Plan 13: Recipe cooking steps + canonical allergen list

**Wave:** 1 (parallel with Plans 12, 14)
**Consumes:** `RecipeEntity` (`data/cookbook/Recipe.kt`); the recipe list
  converter in `data/cookbook/CookbookConverters.kt`; recipe sync payload
  shape in `backend/internal/recipes` + `RecipeDtos.kt`; `AllergenPrefs`
  avoided set; `allAllergens()` in `data/cookbook/allergen/Allergens.kt`.
**Produces:** `RecipeEntity.steps: List<String>`; a cook-mode step-by-step UI
  inside `CookbookScreen`; recipe sync carrying `steps`; canonical allergen
  option list including `peanut` with `none` filtered out.
**Owns exclusively:**
  `android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/**`,
  `android/app/src/main/java/org/greensidegaming/chalkboard/ui/cookbook/**`,
  `android/app/src/main/java/org/greensidegaming/chalkboard/data/ChalkboardDatabase.kt`,
  `backend/internal/recipes/**`, `backend/internal/httpapi/recipes_handlers.go`,
  `backend/db/migrations/0016_recipe_steps.sql`

## Goal

Recipes have ingredients but no cooking steps, so there is nothing to execute
while cooking. Add an ordered `steps` list to the recipe model end to end
(Room, sync, backend, add-recipe form) and a cook-mode screen that walks the
user through the steps one at a time. Separately, the allergen picker is built
only from allergens that appear in recipe data, so it shows a stray `none`
chip and never offers `peanut`; replace that with a canonical allergen list
(including peanut) unioned with recipe-derived allergens, filtering out
`none`.

## Architecture / Tech Stack

Kotlin + Compose + Room; Go backend (chi, pgx, sqlc-style stores). The Room DB
(`ChalkboardDatabase.kt`, `version = 12`, `fallbackToDestructiveMigration()`)
means a new column needs only a version bump, no hand-written `Migration`.
`CookbookConverters` already converts `List<String>` for `ingredients`, so
`steps` reuses it. Recipes sync through `backend/internal/recipes` guarded by
`db.WithHousehold`; the steps column is added to that store and the sync DTO.
Cook mode is in-screen state in `CookbookScreen` (a `selectedRecipe` +
`stepIndex`), not a nav route, to avoid touching `AppShell.kt` (owned by
Plan 12).

## Tasks

### Task 1: Add steps to the recipe model (Room)

- [ ] In `data/cookbook/Recipe.kt`, add `val steps: List<String>` to
      `RecipeEntity` (after `ingredients`).
- [ ] Confirm `CookbookConverters` has a `List<String>` TypeConverter that
      Room applies to the new field (it already serves `ingredients`); if it is
      field-name-specific, generalize it. No new converter if generic.
- [ ] In `ChalkboardDatabase.kt`, bump `version = 12` to `version = 13`.
      Destructive fallback handles the schema change.

### Task 2: Carry steps through sync + backend

- [ ] In `RecipeDtos.kt`, add `steps: List<String>` to the recipe DTO with
      `@SerialName("steps")`, and map it in the entity<->DTO conversions.
- [ ] In `backend/db/migrations/0016_recipe_steps.sql`, add
      `ALTER TABLE recipes ADD COLUMN steps jsonb NOT NULL DEFAULT '[]'::jsonb;`
      (match the existing storage pattern used for `ingredients`; if
      ingredients is `text[]`, mirror that type instead).
- [ ] In `backend/internal/recipes` store + `recipes_handlers.go`, read/write
      `steps` in the same select/insert/sync paths as `ingredients`. Keep the
      `db.WithHousehold` wrapper.

### Task 3: Capture steps in the add-recipe form

- [ ] In `CookbookScreen.kt` `AddRecipe*` form (near the existing
      `allergens` multiline field around line 514), add a "Steps (one per
      line)" multiline field, defaulting to
      `existing?.steps?.joinToString("\n")`.
- [ ] Extend the `onSave` lambda signature and the
      `CookbookViewModel.addRecipe(...)` call to pass
      `steps = splitLines(stepsText)` (reuse the existing `splitLines` helper).

### Task 4: Cook mode (step-by-step execution)

- [ ] In `CookbookScreen.kt`, add in-screen state:
      `var cooking by remember { mutableStateOf<RecipeEntity?>(null) }` and
      `var stepIndex by remember { mutableStateOf(0) }`.
- [ ] Add a "Start cooking" action on a recipe row/detail that sets
      `cooking = recipe; stepIndex = 0`.
- [ ] Add a `CookModeSheet(recipe, stepIndex, onNext, onPrev, onDone)`
      composable: shows `recipe.steps[stepIndex]`, a "Step X of N" label, and
      Prev/Next controls; Next past the last step calls `onDone` (clears
      `cooking`). Empty-steps recipes show a "No steps yet" state instead of
      cook mode.

### Task 5: Canonical allergen list (peanut in, none out)

- [ ] In `data/cookbook/allergen/Allergens.kt`, add
      `val CANONICAL_ALLERGENS = listOf("milk","egg","peanut","tree nut",
      "soy","wheat","fish","shellfish","sesame")` and update `allAllergens`
      to union canonical + recipe-derived, then
      `.filter { it != "none" }` before the existing distinct/sorted.
- [ ] In `CookbookViewModel.kt`, source the picker from the updated
      `allAllergens(...)` so the chips always include peanut and never `none`.

## Verify

- Backend: run the docker one-liner from `CLAUDE.md`
  (`go mod tidy && go vet ./... && go build ./... && go test ./...`) using the
  `golang:1.24-alpine` image; recipes tests green.
- Android: `cd android && ./gradlew.bat :app:compileDebugKotlin
  :app:testDebugUnitTest` green.
- Add a Room/unit test asserting `allAllergens` includes `peanut` and excludes
  `none` given a recipe list containing `none`.
- Manual (emulator): add a recipe with 3 steps, start cooking, step through
  Prev/Next; open the allergen picker and confirm peanut present, none absent.

## Self-Review

- One vertical slice (schema -> sync -> backend -> form -> cook UI + allergen
  fix), upper end of the file-count band (~10 files) but all recipe-domain;
  splitting would collide on `CookbookScreen`/`CookbookViewModel`.
- Cook mode is in-screen state only; `AppShell.kt` untouched (Plan 12 owns it).
- Destructive-fallback DB means no hand-written migration; acceptable pre-GA
  (matches existing project convention). If production data existed, this would
  need a real `Migration`.
