# ADR-0002: Android UX Hardening Batch (Plans 41-45)

## Status

Accepted

## Context

After Plans 28-40 shipped the core Android feature surface, the following
gaps and improvements were identified:

- Chalky (C button), Settings gear, and Logout are only on the Home screen.
  Every non-auth/non-chalky/non-settings screen must expose them.
- Tapping an already-selected bottom nav tab does not pop to the section
  root. Standard Android UX expects it to.
- "View recipe" on the Home TonightCard is a no-op. `TonightDinner` has no
  `recipeId` field, so there is nothing to navigate to.
- The Cookbook has no pre-seeded recipes. Five external CookLang-compatible
  recipe sources were identified for a curated seed set plus on-demand import.
- Meal Plan screen: "Breakfast" label wraps across two lines, space below
  the "Add to Shopping List" button is wasted, cells are too narrow.
- Health screen is one long scroll. Other sections use segmented tabs.
  Target tabs: Weight | Walks | Workouts | Stats | Goals.
- General scroll reduction goal across the app.

## Decision

Five plans in two waves:

- **Wave 1 -- Plan 41**: Introduce a shared `ChalkTopBar` composable
  (`ui/components/ChalkTopBar.kt`) carrying back button, title, C button,
  Settings gear, and Logout. Roll it out to every screen that is not
  Settings, Chalky, or Login.

- **Wave 2 -- Plans 42-45** (parallel, no file conflicts after Plan 41):
  - **Plan 42**: Nav root-reset (single-tap already-selected tab) + View
    Recipe fix (`TonightDinner` adds `recipeId`, AppShell wires navigation
    to `RecipeDetail` in Cookbook).
  - **Plan 43**: Cookbook recipe seeding -- scrape/parse 5 sites at build
    time, produce a JSON seed asset bundled with the APK, seed on first
    launch via a `SeedWorker`. Keep the existing import screen for more.
  - **Plan 44**: Meal Plan layout overhaul -- auto-sizing meal type labels,
    expand cells vertically, remove wasted space below the shopping button,
    ensure the grid fills the screen.
  - **Plan 45**: Health tabs -- replace the scrolling stream with a
    `SegmentedControl` (Weight | Walks | Workouts | Stats | Goals), each
    tab showing only its own content.

## Consequences

- Every screen must import and use `ChalkTopBar`. Plan 41 lands alone in
  Wave 1 specifically to avoid merge conflicts with Wave 2 plans that also
  touch screen files.
- Recipe seeding (Plan 43) is a one-time build-time operation. The seed
  JSON is a committed asset; the sites are not fetched at runtime by default.
- `TonightDinner.recipeId` is a nullable String; Home screen shows "View
  recipe" only when non-null.
- Health Goals tab is a stub (text + edit fields) matching the billing stub
  pattern used in Settings; real goal-tracking is out of scope for this batch.
