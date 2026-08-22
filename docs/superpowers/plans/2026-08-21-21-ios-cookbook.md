# Plan 21: iOS Cookbook screen

**Wave:** 2 (parallel with Plans 22-26)
**Consumes:** shared components (Plan 19); recipes GRDB store +
`ParsedRecipeDto` + `RecipeSyncRepository` (Plan 11); `Syncable` (Plan 20).
**Produces:** `CookbookScreen` + `CookbookViewModel`; `scaleParsed`, pantry
match, allergen filter ports; `DinnerPin` store (consumed by Home + Shopping).
**Owns exclusively:** `ios/Features/Cookbook/**`.

## Goal

Full cookbook parity: recipe list with allergen tags + warnings, detail view
with servings stepper (view-time scale), ingredient checklist with pantry match,
cookware/timers/steps, pin/edit/delete, Cooklang-source editor, cook mode.

## Reference (mirror these)

- `android/.../ui/cookbook/CookbookScreen.kt:49-241`, `CookbookViewModel.kt:39-228`.
- `android/.../data/cookbook/RecipeScaler.kt` (`scaleParsed`),
  `PantryMatch.kt` (`pantryMatch`), `allergen/Allergens.kt`
  (`avoidedInRecipe`, `allAllergens`).

## Tasks

### Task 1: Pure-logic ports

- [ ] `ios/Features/Cookbook/RecipeScaler.swift` - `scaleParsed(_ parsed:
  ParsedRecipeDto, factor: Double) -> ParsedRecipeDto` scaling ingredient +
  cookware quantities (factor <= 0 returns input). Mirror Android exactly.
- [ ] `ios/Features/Cookbook/PantryMatch.swift` - `pantryMatch(_ ingredients:
  [String], pantry: [String]) -> Set<String>` naive case-insensitive substring
  (mirror Android `PantryMatch.kt`).
- [ ] `ios/Features/Cookbook/Allergens.swift` - `avoidedInRecipe`, `allAllergens`.
- [ ] Tests `ios/Tests/CookbookLogicTests.swift` covering all three.

### Task 2: DinnerPin store + allergen prefs

- [ ] `ios/Features/Cookbook/DinnerPin.swift` - GRDB record (id, recipeId,
  updatedTs) + `CookbookSchema.swift` migration (`dinner_pins` table). Register
  via `SchemaMigration` (assembled in Plan 30).
- [ ] `ios/Features/Cookbook/AllergenPrefs.swift` - `UserDefaults`-backed avoided
  set (mirror Android `AllergenPrefs`); no sync (matches Android).

### Task 3: List + detail

- [ ] `CookbookViewModel.swift` (`@MainActor ObservableObject`) - observe
  recipes via a GRDB `ValueObservation` on the store; expose rows with matched/
  total counts + avoided allergens + pantry marks; seed 4 sample recipes on first
  launch (mirror Android seeding).
- [ ] `CookbookScreen.swift` - list of `RecipeCard`; detail via
  `NavigationLink`; servings stepper feeding `scaleParsed`; ingredient checklist
  with pantry marks; cookware/timers/steps; pin/edit/delete.

### Task 4: Editor + cook mode

- [ ] `RecipeEditor.swift` - text fields for title/ingredients/steps/allergens +
  Cooklang `cook_source` paste; save enqueues via `RecipeSyncRepository` (the
  server parses; client shows raw until next sync - mirror Android
  `CookbookViewModel` ponytail note).
- [ ] `CookModeSheet.swift` - step-by-step with prev/next + counter.

### Task 5: Tests

- [ ] `ios/Tests/CookbookViewModelTests.swift` - in-memory DB (recipes +
  dinner_pins migrations), seed, assert row projection (matched counts, avoided
  allergens), pin writes `DinnerPin`.

## Verify

```bash
cd ios && xcodegen generate
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-Review

- `scaleParsed`/`pantryMatch`/allergen ports match Android outputs on the same
  inputs (unit-tested).
- `DinnerPin` store is the seam Home (28) + Shopping (27) consume - its read API
  is public.
- Editor does not parse Cooklang client-side (server authoritative), matching
  Android.
- Windows caveat: authored blind; Mac run is the real verify.
