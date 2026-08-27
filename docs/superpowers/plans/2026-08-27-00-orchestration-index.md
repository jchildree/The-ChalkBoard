# Orchestration Index - UX Hardening Batch (Plans 41-45)

ADR: `docs/superpowers/adrs/0002-android-ux-hardening-batch.md`

## Wave structure

### Wave 1 (execute alone, commit before Wave 2 starts)

| Plan | File | Description |
|------|------|-------------|
| 41 | `2026-08-27-41-shared-top-bar.md` | ChalkTopBar composable + rollout to all screens |

Wave 1 must be fully committed before any Wave 2 plan touches the repo. Plan
41 owns `AppShell.kt` and every screen file -- Wave 2 plans that also edit
screen files depend on Plan 41's changes being in place.

### Wave 2 (parallel, no file conflicts)

| Plan | File | Description | Exclusive files |
|------|------|-------------|-----------------|
| 42 | `2026-08-27-42-nav-fixes.md` | Nav root-reset + View Recipe fix | `AppShell.kt`, `HomeScreen.kt`, `HomeViewModel.kt` |
| 43 | `2026-08-27-43-cookbook-seeding.md` | Recipe seed asset + loader | `RecipeSeedLoader.kt`, `ChalkboardApp.kt`, `recipes_seed.json`, `seed_recipes.py` |
| 44 | `2026-08-27-44-mealplan-layout.md` | Meal Plan layout overhaul | `MealPlanScreen.kt` |
| 45 | `2026-08-27-45-health-tabs.md` | Health screen tabbed layout | `HealthScreen.kt` |

Plans 42-45 share no files. Execute in parallel after Plan 41 is committed.

## Collision rule

No Wave 2 plan edits any file listed in Plan 41's ownership table before
Plan 41 is committed. Shared read-only access (e.g., Plan 42 reading
`CookbookScreen.kt` to change `RecipeDetail` visibility) is permitted.

## Seam verification checklist

Run after all Wave 2 plans are committed:

```
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
```

Manual checks:
- [ ] Every tab screen (Home, Family, Calendar, Cookbook, Health) shows C + gear + logout
- [ ] Every sub-screen (Projects, Randomizer, Shopping, Import Recipe) shows back + C + gear + logout
- [ ] Settings and Chalky screens do NOT show the top-bar cluster
- [ ] Calendar tab -> "Meal Plan" segment -> Meal Plan fills screen, no label wrap
- [ ] Health tab -> five segments, Goals shows stub
- [ ] Home -> "View recipe" on TonightCard -> navigates to recipe detail
- [ ] Tap already-selected tab -> pops to tab root
- [ ] Cookbook -> pre-seeded recipes visible on fresh install

## Status

| Plan | Status |
|------|--------|
| 41 | ready |
| 42 | ready |
| 43 | ready |
| 44 | ready |
| 45 | ready |
