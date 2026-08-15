# Plan ios-04: Cookbook, randomizer, allergens

**Wave:** 3 (parallel with ios-03, ios-05..08)
**Consumes:** `SyncEngine` (ios-02); `/v1/recipes/sync` (canonical:
`data/cookbook/RecipeDtos.kt` + `recipes_handlers.go`).
**Produces:** recipe list/detail with pantry match; dinner randomizer; allergen
avoid-list filter + warnings.
**Owns exclusively:** `ios/Features/Cookbook/**`.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Mirror the Android cookbook: browse/detail, pantry-match, pin-to-dinner, the
slot-machine randomizer, and the household allergen filter + warnings.

## Steps

- [ ] GRDB `recipes` table + recipe sync channel via `SyncEngine`
  (`RecipeDtos.swift` matching `RecipeDtos.kt`; allergens list included).
- [ ] Pure ports + XCTest against the Android vectors: `spin` (randomizer,
  `RecipeRandomizerTest.kt`), `pantryMatch` (`PantryMatchTest.kt`),
  `avoidedInRecipe` / `allAllergens` (`AllergensTest.kt`).
- [ ] Allergen avoid-list persisted locally (UserDefaults-backed, mirror
  `AllergenPrefs.kt`).
- [ ] `CookbookView` (list + filter chips + hide-flagged), `RecipeDetailView`
  (warning banner), `RandomizerView` (reels + shake), pin-to-dinner.
- [ ] XCTest for randomizer determinism, allergen match, pantry match.

## Verify

```bash
cd ios && xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-review

- Randomizer/allergen/pantry-match are pure, unit-tested against Android vectors.
- Recipe DTO field-matches the Go handler (allergens serialization).
- Avoid-list device-local (matches Android); no new sync channel.
