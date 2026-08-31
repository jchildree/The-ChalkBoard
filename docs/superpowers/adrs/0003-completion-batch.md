# ADR-0003: Completion Batch - CookLang Seeding and Button Audit

## Status

Accepted

## Context

Plans 41-45 shipped with two gaps:

1. `recipes_seed.json` contains 16 placeholder entries with `cookSource: "fallback"`
   and non-canonical allergen names ("dairy", "gluten"). Plan 43 produced a minimal
   fallback set instead of real CookLang content.

2. No systematic button/navigation audit had been run. The `view-recipe/{recipeId}`
   route in AppShell creates a fresh ViewModel scoped to that route, causing
   `state.rows` to be empty on the first compose frame and silently skipping
   RecipeDetail render. The `onEdit` and `onStartCooking` handlers both
   `popBackStack()` instead of taking any meaningful action.

## Decision

**CookLang seeding:** Author CookLang markup inline (not web-scraped at build time).
This avoids runtime network dependencies and brittle HTML parsing. The 16 existing
recipes get proper `cookSource` CookLang; 15 new recipes are added to reach ~31 total.
Allergen names are normalized to canonical values (milk, egg, peanut, tree_nut, soy,
wheat, fish, shellfish, sesame).

**ViewModel scoping:** The `view-recipe/{recipeId}` route scopes its CookbookViewModel
to the COOKBOOK tab's BackStackEntry so it shares the already-loaded state.

**Button audit:** Full read of all screen files; every dead or no-op handler is fixed
with the smallest change that makes it do the intended action.

## Consequences

- `recipes_seed.json` grows from 16 to 31 recipes; existing users who have already
  seeded will not get the new recipes (seed guard is a one-time flag). This is
  acceptable for community content - existing import flow adds more.
- The ViewModel scoping change requires the COOKBOOK tab BackStackEntry to exist
  before navigating to `view-recipe/`; this is guaranteed because the only entry
  point to that route is from the Cookbook tab or HomeScreen (which navigates
  via AppShell where the tab graph is always initialized).
