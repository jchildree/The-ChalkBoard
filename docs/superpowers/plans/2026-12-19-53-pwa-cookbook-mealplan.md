# Plan 53: PWA Cookbook and meal plan

**Status:** built 2026-12-19 on feat/pwa-wave2; exercised in Chrome against a local stack (fresh DB); needs real-iPhone check (Plan 54). Tested: list, search, Cooklang detail with scaling, add to shopping list, plan a recipe, custom meal, remove, week to shopping list, Home 'Tonight'. Plain recipes show text lines and do not scale. Pantry-aware aggregation (/shopping/aggregate) is not used.
**Depends on:** Plan 50 committed
**Owns:** `web/js/cookbook.js`, `web/js/mealplan.js`

## Goal

Browse and search recipes, open a recipe, add ingredients to the shopping list, and plan meals by day. Cook mode and timers are out of scope for v1.

## Steps

1. **Read first:** the recipe and meal-plan handlers, the Cooklang render/scale rules (plans 15-17), and the Android DTOs. Write down exact field names and routes before coding.
2. Overwrite the stub module(s) you own with `render(container)` implementations.
   Do not edit `router.js` or any other shared file.
3. Online only: every action calls the API; failures show a clear message and
   a retry. No local cache, no queue.
4. Respect roles: kids see only what the Android kid UI shows; hide, and rely
   on the server to enforce.
5. No inline script or style (CSP). Reuse `api.js` and `style.css`; add
   area styles to a section at the end of `style.css` only if unavoidable.
6. Tests: Go tests for any new or changed handler; a manual checklist in this
   file for the screens, run on a real iPhone in Plan 54.

## Done when

A recipe can be viewed and scaled, its ingredients sent to the shopping list, and a meal assigned to a day; tonight's dinner appears on Home.
