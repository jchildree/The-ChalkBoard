# Plan 27: iOS Shopping

**Wave:** 3 (parallel with Plans 28, 29)
**Consumes:** shared components (Plan 19); recipes store + `scaleParsed` (Plan
21); `CalendarEvent` store (Plan 23); pantry store read (Plan 22, via public API).
**Produces:** `ShoppingScreen` + VM; aggregate call; aisles GET/PUT; pantry
cross-out.
**Owns exclusively:** `ios/Features/Shopping/**`.

## Goal

Mode toggle (ad-hoc / calendar-range); recipe multiselect; scale stepper
(0.5-4.0); generate -> aggregate -> aisle-grouped result with pantry-matched
items struck through. Aggregate via `POST /v1/shopping/aggregate`; aisles via
`GET/PUT /v1/shopping/aisles`.

## Reference (mirror these)

- `android/.../ui/shopping/ShoppingScreen.kt:54-303`, `ShoppingViewModel.kt:36-132`.
- `android/.../data/shopping/ShoppingDtos.kt`, `ShoppingRepository.kt:16-31`
  (`recipeIdsInRange`, `aggregate`).

## Tasks

### Task 1: DTOs + API

- [ ] `ShoppingDtos.swift` - `AggregateRequest(recipeIds,inline,scale)`,
  `InlineSource(cookSource,scale)`, `LineItemDto`, `AisleDto`, `AggregateResponse
  (aisles,ungrouped)`, `AislesConf(conf)`. camelCase via decoder strategy;
  verify snake_case wire (`recipe_ids`, `cook_source`) matches Go tags.
- [ ] `ApiClient` extension: `aggregateShopping`, `getAisles`, `putAisles`.

### Task 2: Range logic

- [ ] `ShoppingRange.swift` - `recipeIdsInRange(events:pinnedRecipeId:start:end:)`
  mirroring Android limitation (events carry no recipe link -> returns pinned
  dinner when range non-empty). Unit test.

### Task 3: Screen + VM

- [ ] `ShoppingViewModel.swift` - recipe list from the recipes store; selected
  ids; `scale` state; `setScale`; `generate()` builds `AggregateRequest` (scale
  passed through); pantry cross-out via `pantryMatch` (reuse Plan 21 port);
  calendar mode reads `CalendarEvent` store + dinner pin.
- [ ] `ShoppingScreen.swift` - mode toggle, recipe picker, range date pickers,
  scale stepper, generate button, aisle-grouped result list with strikethrough.

### Task 4: Tests

- [ ] `ios/Tests/ShoppingTests.swift` - `recipeIdsInRange`; scale chosen == scale
  sent (build request, assert); aggregate response decodes aisle groups from a
  stubbed 200.

## Verify

```bash
cd ios && xcodegen generate
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-Review

- `@SerialName`-equivalent keys match Go JSON tags (the 16->18 Android seam,
  re-verified for iOS).
- Scale flows UI -> request unchanged; server applies factor (parity).
- Calendar-range limitation matches Android (pinned dinner fallback).
- Windows caveat: authored blind; Mac run is the real verify.
