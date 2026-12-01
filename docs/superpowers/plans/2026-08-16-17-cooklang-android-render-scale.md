# Plan 17: Android cook_source model + structured render + view-time scaler

**Wave:** 2 (parallel with Plan 16; both depend on Plan 15)
**Consumes:** `recipes.cook_source` column + `ParsedRecipe` JSON shape
  (`parsed:{ingredients,cookware,timers,steps,metadata,servings}`) from the
  recipe sync response (Plan 15); existing `RecipeEntity`
  (`data/cookbook/Recipe.kt`), `RecipeDto`/`RecipeSyncRequest`/`RecipeSyncResponse`
  (`data/cookbook/RecipeDtos.kt`), `CookbookConverters`, `CookbookScreen`,
  `CookbookViewModel`, `ChalkboardDatabase` (version 13).
**Produces:**
  - `RecipeEntity.cookSource: String` + `cook_source` in the sync DTO.
  - `ParsedRecipeDto` (Kotlin mirror of Plan 15's `parsed`) carried on
    `RecipeDto` and stored on `RecipeEntity` as JSON (rendered offline; refreshed
    on sync).
  - `fun scaleParsed(parsed: ParsedRecipeDto, factor: Double): ParsedRecipeDto`
    view-time serving scaler.
  - Cookbook detail UI: structured ingredient/cookware/timer lists, a servings
    stepper that live-scales quantities, and a `cook_source` editor field.
**Owns exclusively:**
  `android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/**`,
  `android/app/src/main/java/org/greensidegaming/chalkboard/ui/cookbook/**`,
  `android/app/src/main/java/org/greensidegaming/chalkboard/data/ChalkboardDatabase.kt`,
  `android/app/src/test/java/org/greensidegaming/chalkboard/data/cookbook/**`

## Cooklang syntax note (from Plan 15 execution)

Canonical `.cook` authored on Android must use `>> servings: N` for metadata
(NOT YAML front-matter) and `{}` on bare cookware/ingredients (`#bowl{}`,
`@salt{}`). The editor hint and any sample/test sources follow this.

## Goal

Recipes gain canonical Cooklang as their source of truth on Android: the model
stores `cook_source`, sync carries it plus the server-parsed structure, and the
cookbook screen renders structured ingredients/cookware/timers with a servings
stepper that recomputes quantities live (view-time only, nothing saved). The
add/edit form writes `cook_source` directly so users author Cooklang. Parsing is
server-side (decided); a freshly edited recipe shows its raw source until the
next sync fills in `parsed`.

## Architecture / Tech Stack

Kotlin + Compose + Room + kotlinx.serialization. Room uses
`fallbackToDestructiveMigration`, so new columns need only a version bump.
`cook_source` is a plain `String` column; the parsed structure is stored as a
serialized JSON string via a new TypeConverter (kept out of the sync-critical
path -- it is display cache, refreshed every pull). The scaler is a pure
function over `ParsedRecipeDto`, unit-tested. The servings stepper is in-screen
state in `CookbookScreen` (like the existing cook-mode `stepIndex`), so
`AppShell` is untouched.

## Tasks

### Task 1: Parsed DTO + entity fields

- [ ] In `RecipeDtos.kt` add serializable mirrors of Plan 15's parsed shape:
      `ParsedIngredientDto(name, quantity: Double, unit)`,
      `ParsedCookwareDto(name, quantity: Double)`,
      `ParsedTimerDto(name, seconds: Double, raw)`,
      `ParsedRecipeDto(ingredients, cookware, timers, steps: List<String>,
      metadata: Map<String,String> = emptyMap(), servings: Int = 0)`, all with
      `@SerialName`. Add `@SerialName("cook_source") val cookSource: String = ""`
      and `@SerialName("parsed") val parsed: ParsedRecipeDto? = null` to
      `RecipeDto`.
- [ ] In `Recipe.kt` add `val cookSource: String` and
      `val parsed: ParsedRecipeDto?` to `RecipeEntity` (nullable; empty until
      first sync for legacy rows).

### Task 2: Converter + DB version

- [ ] In `CookbookConverters.kt` add a `ParsedRecipeDto?` <-> `String`
      TypeConverter using `kotlinx.serialization.json.Json` (null <-> `""`).
- [ ] In `ChalkboardDatabase.kt` bump `version = 13` to `version = 14`.
      Destructive fallback handles the schema change.
- [ ] Register the Json instance (reuse an existing app-level `Json` if one
      exists in the cookbook/sync layer; otherwise a private
      `Json { ignoreUnknownKeys = true }` in the converter).

### Task 3: Entity <-> DTO mapping + sync

- [ ] Wherever `RecipeEntity` <-> `RecipeDto` conversion lives (search
      `data/cookbook` and `data/sync/SyncRepository.kt` for the recipe mapping),
      map `cookSource` both directions and copy `parsed` from DTO into the entity
      on pull. On push, send `cookSource`; `parsed` is server-computed so push
      may omit it (DTO default null).
- [ ] Confirm the recipe sync round-trip compiles with the new fields; no cursor
      or LWW change.

### Task 4: View-time scaler

- [ ] Create `data/cookbook/RecipeScaler.kt`:
      ```kotlin
      fun scaleParsed(parsed: ParsedRecipeDto, factor: Double): ParsedRecipeDto
      ```
      Multiply every ingredient/cookware `quantity` by `factor` (leave qty 0 as
      0 -- unquantified stays unquantified). Timers, steps, metadata unchanged.
      `factor <= 0` returns the input unscaled.
- [ ] `data/cookbook/RecipeScalerTest.kt`: qty 2 at factor 1.5 -> 3.0; qty 0
      stays 0; factor 0 is a no-op.

### Task 5: Structured detail render + servings stepper

- [ ] In `CookbookScreen.kt` recipe detail, when `recipe.parsed != null` render
      three sections: Ingredients (`name` + formatted `quantity`+`unit`),
      Cookware, Timers (`raw` label). Fall back to the existing newline
      `ingredients` render when `parsed == null`.
- [ ] Add in-screen state `var servingsFactor by remember { mutableStateOf(1.0) }`
      and a stepper (0.5x .. 4x, step 0.5) that renders
      `scaleParsed(recipe.parsed, servingsFactor)`. Show the base servings from
      `parsed.servings` when > 0 (e.g. "Serves 4 -> 6"). Format quantities with
      no trailing `.0` (whole numbers show as integers).
- [ ] Keep the existing cook-mode step walker; feed it `parsed.steps` when
      available, else the legacy `steps` list.

### Task 6: Cook_source editor

- [ ] In the `AddRecipe*` form, add a "Recipe (Cooklang)" multiline field
      bound to `cookSource`, defaulting to `existing?.cookSource`. Add a one-line
      hint: `@ingredient{qty%unit}  #cookware  ~{time}`.
- [ ] Extend the `onSave` lambda + `CookbookViewModel.addRecipe(...)` to pass
      `cookSource`. Leave the legacy `ingredients`/`steps` fields in the form for
      now (backfill/back-compat); `cookSource` wins when non-empty.
      ```kotlin
      // ponytail: server parses cook_source; the edited recipe shows raw
      // source until the next sync returns parsed. Add a Kotlin parser only if
      // offline structured preview is requested.
      ```

## Verify

- `cd android && ./gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest`,
  green. Scaler test included.
- Manual (emulator, backend running): create a recipe with
  `@flour{200%g}\n@egg{2}\n\nMix.`, sync, open detail: ingredients render
  structured; set stepper to 2x -> flour 400 g, egg 4; cook mode walks the
  parsed step.
- Legacy recipe (no cook_source authored) still renders via the newline
  fallback and, after one sync, shows synthesized parsed ingredients.

## Self-Review

- One Android vertical: DTO -> entity -> converter/version -> mapping -> scaler
  -> render + editor. ~7 files (incl. test). In band.
- Only this plan bumps `ChalkboardDatabase` version among wave-2/3 Android plans;
  Plan 18 adds no entity, so no version collision.
- Servings stepper is in-screen state -> `AppShell.kt` untouched. Disjoint from
  Plan 16 (backend-only) in the same wave.
- Parsed structure is display cache refreshed on pull; scaler is view-time only,
  matching the decided "view-time scaling, nothing persisted".
