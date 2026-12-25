# Plan 58: Recipe favorites (backend, Android, web app)

**Status:** done in PR #135. The two-device check is still open.

**Goal:** each person can heart recipes and filter the cookbook to them.

**Start from:** `main` after PR #134 is merged (it edits `CookbookScreen.kt` and `cookbook.js`). Branch `feat/recipe-favorites`.

**Decided:**

- Hearts belong to one person and follow them across devices. A `users` row is per household, so favorites are per person per family.
- "Favorites" is a filter on the cookbook list, not a separate screen.
- Kids have no cookbook, so the route sits in the adult group.

**Contract (both clients):**

`POST /household/favorites/sync`

```json
{ "favorites": [ { "recipe_id": "abc", "favorite": true, "updated_ts": 1798000000000 } ] }
```

The response has the same shape and holds every row for the signed-in user. Newest `updated_ts` wins per recipe. An un-heart is `favorite: false`, never a delete. No cursor: the list is small.

## Task 1: Backend

Files:

- Create `backend/db/migrations/0045_recipe_favorites.sql` (check the number is still free).
- Create `backend/internal/prefs/favorites.go`.
- Edit `backend/internal/httpapi/prefs_handlers.go` and the adult group in `auth_handlers.go` (next to `/household/allergens/sync`).
- Create `backend/internal/httpapi/favorites_integration_test.go`.

Table:

```sql
CREATE TABLE recipe_favorites (
    household_id uuid    NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    user_id      uuid    NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    recipe_id    text    NOT NULL,
    favorite     boolean NOT NULL,
    updated_ts   bigint  NOT NULL,
    PRIMARY KEY (user_id, recipe_id)
);
ALTER TABLE recipe_favorites ENABLE ROW LEVEL SECURITY;
ALTER TABLE recipe_favorites FORCE ROW LEVEL SECURITY;
CREATE POLICY recipe_favorites_isolation ON recipe_favorites
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);
GRANT SELECT, INSERT, UPDATE, DELETE ON recipe_favorites TO chalkboard_app;
```

No foreign key on `recipe_id`: a heart may arrive before the recipe does.

Store: inside `db.WithHousehold`, upsert each row with `ON CONFLICT (user_id, recipe_id) DO UPDATE ... WHERE recipe_favorites.updated_ts < EXCLUDED.updated_ts`, then select by `user_id`. The user id comes from the principal, never from the body.

Tests first:

- [ ] Older write does not override a newer one.
- [ ] Two members of one household see only their own hearts.
- [ ] Another household sees nothing.
- [ ] A kid gets 403.

## Task 2: Android

Files:

- Create `data/cookbook/Favorite.kt`: entity `recipe_favorites(recipeId, favorite, updatedTs, pending)` and its DAO.
- `data/ChalkboardDatabase.kt`: `DB_VERSION` 28 to 29, `MIGRATION_28_29`, commit the exported schema.
- `data/sync/SyncRepository.kt`: `toggleFavorite(recipeId)` and `syncFavorites()`, following `syncAllergens`.
- `data/sync/SyncWorker.kt`: add to `syncAll`, adults only. This also uploads hearts before a family switch wipes the phone.
- `data/remote`: DTO and API call.
- `ui/cookbook/CookbookViewModel.kt`: favorite ids in `CookbookUiState`, `favoritesOnly` flag.
- `ui/cookbook/CookbookScreen.kt`: "Favorites" chip on the Import / Dinner spinner row, heart on `RecipeCard` and in `RecipeDetail`.

Rules:

- The sync applies a server row only when its `updatedTs` is newer than the local one, then clears `pending` for rows it sent that have not changed since.
- Heart buttons are at least `MinTapTarget` and have content descriptions "Add to favorites" / "Remove from favorites".
- Empty filter text: "No favorites yet. Tap the heart on a recipe."
- `view-recipe/{recipeId}` in `AppShell.kt` also uses `RecipeDetail`: wire the heart there too.

Tests:

- [ ] Unit test for the merge rule (newer server row wins, newer local row survives).
- [ ] `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`

## Task 3: Web app

File: `backend/internal/httpapi/web/js/cookbook.js`.

- Load favorites with the recipes. If the call fails, show the list without hearts.
- "Favorites" toggle button above the search box; keep its state in a module variable beside `lastQuery`.
- Heart button on each row (outside the link, so it does not open the recipe) and on the detail page.
- A failed toggle puts the heart back and shows the error.

Checks:

- [ ] `webapp_test.go` passes.
- [ ] Manual, isolated compose project: heart on Android, see it on the web app, and the reverse.

## Done when

Backend and Android CI pass, and the two-device check above works. Release needs a Pi update and a new Android build. Deploy the Pi first: an old server answers the new app with 404 and the sync reports a failure.
