# Plan 43 - Cookbook Recipe Seeding

## Goal

Bundle a curated starter set of ~30 recipes from 5 external sources as a
committed asset. Seed the local Room database on first launch. Preserve the
existing import screen for adding more recipes on demand.

## Context

Sources:
- `https://nicholaswilde.io/recipes/` (CookLang)
- `https://net-mist-cooking-book.netlify.app/` (Markdown/web)
- `https://bonmot.ca/~daniel/Recipes/` (HTML)
- `https://mgw.dumatics.com/a_diabetics_journal/` (HTML)
- `https://github.com/cooklang/awesome-cooklang-recipes` (CookLang directory)

Seeded recipes get `isCommunity = true` and `id` prefixed `"seed-"`. The
backend sync treats community recipes as read-only (no push). Seeding is
guarded by a `SharedPreferences` boolean so it runs only on first launch.

Wave 2 plan -- exclusively owns `data/cookbook/RecipeSeed*`, the assets
directory, and `ChalkboardApp.kt`. No conflicts with Plans 41, 42, 44, 45.

## Seam contract

**Produces:**
- `android/app/src/main/assets/recipes_seed.json` (committed)
- `data/cookbook/RecipeSeedLoader.kt`
- `ChalkboardApp.kt` seeding call on first launch

**Consumes:**
- `RecipeEntity`, `RecipeDao`, `ChalkboardDatabase` (read-only references)

## Tasks

### Task 1 - Write the scraping script

File: `scripts/seed_recipes.py`

Python 3 script using `requests` and `beautifulsoup4`. Run once by a
developer; output is committed; script is not invoked at build time or
runtime.

The script:
1. Fetches each source URL and paginates/follows links to individual recipes.
2. For CookLang sources (nicholaswilde, awesome-cooklang-recipes): parses
   `.cook` file text into `ingredients` (list of strings formatted as
   "quantity unit name") and `steps` (list of step strings).
3. For HTML sources (bonmot, mgw, net-mist): extracts recipe title,
   ingredient list items, and instruction paragraphs/list items.
4. Maps each recipe to the JSON shape below.
5. Writes `android/app/src/main/assets/recipes_seed.json`.

Target: 5-8 recipes per source, ~30 total. Skip recipes with no parseable
ingredients or steps.

Output JSON shape (array of objects):

```json
[
  {
    "id": "seed-nicholaswilde-pasta-aglio",
    "title": "Pasta Aglio e Olio",
    "description": "Classic Italian garlic and oil pasta.",
    "minutes": 20,
    "ingredients": ["400g spaghetti", "6 cloves garlic", "60ml olive oil"],
    "steps": ["Boil pasta until al dente.", "Saute garlic in oil until golden."],
    "allergens": ["wheat"],
    "cuisine": "Italian",
    "protein": "none",
    "cookSource": ">> servings: 4
>> time: 20 minutes

Cook @spaghetti{400%g} ...",
    "parsed": null,
    "isCommunity": true,
    "updatedTs": 0,
    "deleted": false,
    "rowVersion": 0
  }
]
```

`allergens` is inferred from a keyword scan of ingredients against the
canonical allergen list in `Allergens.kt` (`milk`, `egg`, `peanut`,
`tree nut`, `soy`, `wheat`, `fish`, `shellfish`, `sesame`), then hand-audited.
Hidden sources count: soy sauce adds `wheat`, dashi and Worcestershire add
`fish`, ghee adds `milk`.

`cookSource` holds the recipe's Cooklang text, not a source name. Source
attribution is not stored yet. Servings come from its `>> servings:` header
(`recipeServings` in `RecipeVisual.kt`) because `parsed` is `null`.

Existing installs keep their original seed: the `recipes_seeded` flag blocks
a reseed, so allergen corrections reach new installs only.

Recipe visuals are derived, not stored: an emoji from the title and a
pastel gradient from the id (`RecipeVisual.kt`). Add an `imageUrl` field when
real photos exist.

`updatedTs = 0` and `rowVersion = 0` tell the sync engine these rows came
from a seed (last-write-wins will overwrite them on first server sync if the
server has a newer version, which it won't since they are community-only).

### Task 2 - Run the script and commit the asset

```bash
pip install requests beautifulsoup4
python scripts/seed_recipes.py
```

Verify the output file exists and contains >= 20 valid entries. Commit
`android/app/src/main/assets/recipes_seed.json` alongside the plan
implementation.

### Task 3 - RecipeSeedLoader

File: `android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/RecipeSeedLoader.kt`

```kotlin
class RecipeSeedLoader(
    private val context: Context,
    private val recipeDao: RecipeDao,
) {
    suspend fun seedIfNeeded(prefs: SharedPreferences) {
        if (prefs.getBoolean("recipes_seeded", false)) return
        val json = context.assets.open("recipes_seed.json")
            .bufferedReader().use { it.readText() }
        val type = object : TypeToken<List<RecipeEntity>>() {}.type
        val recipes: List<RecipeEntity> = Gson().fromJson(json, type)
        recipes.forEach { recipeDao.upsert(it) }
        prefs.edit().putBoolean("recipes_seeded", true).apply()
    }
}
```

`Gson` is already a transitive dependency via Retrofit. `TypeToken` handles
the generic list deserialization. If `Gson` is not available, use
`kotlinx.serialization` with `Json.decodeFromString<List<RecipeEntity>>()` --
check `build.gradle.kts` for which is present.

Note: `ParsedRecipeDto` field in `RecipeEntity` uses a Room TypeConverter.
Set `parsed = null` in seed data to avoid converter issues; full CookLang
parse happens lazily in the UI when the user opens a recipe.

### Task 4 - Wire seeding into ChalkboardApp

In `ChalkboardApp.kt`, after `super.onCreate()`:

```kotlin
val prefs = getSharedPreferences("chalkboard_seed", Context.MODE_PRIVATE)
CoroutineScope(Dispatchers.IO).launch {
    val db = ChalkboardDatabase.getInstance(this@ChalkboardApp)
    RecipeSeedLoader(this@ChalkboardApp, db.recipeDao()).seedIfNeeded(prefs)
}
```

Import `kotlinx.coroutines.CoroutineScope`, `kotlinx.coroutines.Dispatchers`,
`kotlinx.coroutines.launch`.

### Task 5 - Build + test

```
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
```

Manual verification:
- Fresh install (clear app data) -> Cookbook tab shows seeded recipes
- Second launch -> no duplicate seeding (prefs flag prevents it)
- Existing import screen still works for additional recipes

## File ownership

Exclusive (Wave 2): `data/cookbook/RecipeSeedLoader.kt` (new),
`ChalkboardApp.kt`, `android/app/src/main/assets/recipes_seed.json` (new),
`scripts/seed_recipes.py` (new)
