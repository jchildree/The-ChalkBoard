# Plan 18: Android shopping-list UI (calendar-range + ad-hoc) + pantry cross-out

**Wave:** 3 (depends on Plans 16 and 17)
**Consumes:**
  - `POST /v1/shopping/aggregate`, `GET/PUT /v1/shopping/aisles` (Plan 16).
  - `RecipeEntity.cookSource` + `ParsedRecipeDto` + `scaleParsed` (Plan 17,
    `data/cookbook`).
  - Existing `CalendarEvent` (`data/calendar/CalendarEvent.kt`) for the
    date-range recipe feed; `PantryItemEntity`/`PantryDao`
    (`data/inbox/Pantry.kt`) and `pantryMatch` (`data/cookbook/PantryMatch.kt`)
    for cross-out; `ChalkboardApi` (`data/remote/ChalkboardApi.kt`).
**Produces:**
  - `ShoppingApi` methods on `ChalkboardApi` + shopping DTOs.
  - `ui/shopping/ShoppingScreen` + `ShoppingViewModel`: two source modes
    (calendar date range, ad-hoc recipe multi-select), aisle-grouped result,
    pantry-owned items shown struck-through.
  - Nav entry to the shopping screen.
**Owns exclusively:**
  `android/app/src/main/java/org/greensidegaming/chalkboard/ui/shopping/**`,
  `android/app/src/main/java/org/greensidegaming/chalkboard/data/shopping/**`,
  `android/app/src/main/java/org/greensidegaming/chalkboard/data/remote/ChalkboardApi.kt`,
  `android/app/src/test/java/org/greensidegaming/chalkboard/data/shopping/**`

> Nav wiring: add the shopping route/entry through whatever nav registry is in
> use. If that registry lives in `AppShell.kt` (owned historically by home
> plans), run the collision check first; prefer reaching the screen from an
> existing cookbook action if `AppShell` has an in-flight change.

## Goal

Turn recipes into a real shopping list on Android. The user either picks a
calendar date range (aggregate every recipe scheduled in it) or ad-hoc
multi-selects recipes, chooses a scale, and gets an aisle-grouped, de-duplicated
list from Plan 16's endpoint. Items the household already has (pantry) render
struck-through so the user buys only what is missing.

## Architecture / Tech Stack

Kotlin + Compose + Retrofit + Room. All aggregation math is server-side (Plan
16); this plan sends recipe ids (or inline cook_source) + scale and renders the
response. The calendar-range mode reads scheduled recipes from the local
`CalendarEvent` table (whatever field links an event to a recipe id) and passes
those ids. Pantry cross-out reuses the existing `pantryMatch` substring helper
against the returned line-item names. View-time scale reuses Plan 17's chosen
factor concept but sends the raw scale to the server for the authoritative sum.

## Tasks

### Task 1: Shopping DTOs + API

- [ ] Create `data/shopping/ShoppingDtos.kt`: serializable
      `AggregateRequest(recipeIds: List<String>, inline: List<InlineSource> =
      emptyList(), scale: Double = 1.0)`,
      `InlineSource(cookSource: String, scale: Double = 1.0)`,
      `LineItemDto(name, quantity: Double, unit)`,
      `AisleDto(name, items: List<LineItemDto>)`,
      `AggregateResponse(aisles: List<AisleDto>, ungrouped: List<LineItemDto>)`,
      `AislesConf(conf: String)`. Match Plan 16 `@SerialName`s exactly.
- [ ] Add to `ChalkboardApi`:
      ```kotlin
      @POST("v1/shopping/aggregate")
      suspend fun aggregateShopping(@Body request: AggregateRequest): Response<AggregateResponse>

      @GET("v1/shopping/aisles")
      suspend fun getAisles(): Response<AislesConf>

      @PUT("v1/shopping/aisles")
      suspend fun putAisles(@Body request: AislesConf): Response<AislesConf>
      ```
      Add the `PUT` import from `retrofit2.http`.

### Task 2: Repository + calendar recipe feed

- [ ] Create `data/shopping/ShoppingRepository.kt`:
      `suspend fun aggregate(recipeIds, scale): AggregateResponse` (wraps the
      API), and
      `suspend fun recipeIdsInRange(startTs, endTs): List<String>` reading
      `CalendarEvent` rows whose recipe link falls in the range. Locate the
      event->recipe field first (grep `CalendarEvent` for `recipe`); if events
      carry no recipe id, fall back to the `DinnerPin` recipe only and note the
      limitation in the ViewModel.
- [ ] Pull pantry names via `PantryDao` for cross-out.

### Task 3: ViewModel

- [ ] `ui/shopping/ShoppingViewModel.kt` with UI state: source mode
      (`Calendar` | `AdHoc`), selected recipe ids (ad-hoc), date range
      (calendar), scale, `AggregateResponse?`, pantry name set, loading/error.
- [ ] `generate()`: resolve recipe ids from the active mode, call
      `repository.aggregate(ids, scale)`, store result. Compute struck-through
      items with `pantryMatch(item.name, pantryNames)` per aisle.

### Task 4: Screen

- [ ] `ui/shopping/ShoppingScreen.kt`: mode toggle; ad-hoc = recipe multiselect
      (observe recipes from `RecipeDao`); calendar = simple start/end date
      pickers (native `DatePicker`); a scale stepper (0.5x..4x, reuse the format
      from Plan 17); a "Generate list" button; results as aisle sections with
      line items. Pantry-owned items render with
      `textDecoration = TextDecoration.LineThrough`. Empty/loading/error states.
- [ ] Quantity formatting: whole numbers without `.0`, unit appended when
      present.

### Task 5: Navigation

- [ ] Add a way to reach `ShoppingScreen` (nav route or a cookbook toolbar
      action). Run the collision check on the nav host file before editing.

### Task 6: Tests

- [ ] `data/shopping/ShoppingRepositoryTest.kt` (or a ViewModel test): given a
      stubbed `AggregateResponse` and a pantry containing "flour", assert the
      flour line item is flagged struck-through and a non-pantry item is not.
      Assert `recipeIdsInRange` filters by the range bounds.

## Verify

- `cd android && ./gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest`,
  green.
- Manual (emulator, backend + Plans 15/16/17 live): ad-hoc select two recipes,
  scale 2x, Generate -> aisle-grouped, summed, doubled list; pantry item struck
  through. Switch to calendar mode over a range containing a scheduled recipe ->
  its ingredients appear.

## Self-Review

- One Android vertical: DTO/API -> repository (+calendar feed) -> ViewModel ->
  screen -> nav -> test. ~6 files. In band.
- Adds no Room entity -> no `ChalkboardDatabase` version bump, no collision with
  Plan 17 (wave 2, already committed before this wave).
- Consumes only committed seams (Plan 16 endpoints, Plan 17 model). All
  aggregation stays server-side; client renders + cross-outs only.
- Pantry cross-out reuses existing `pantryMatch` (`ponytail:` naive substring
  already noted at its definition) -- no new matching logic.
