# Plan 44 - Meal Plan Layout Overhaul

## Goal

Fix three layout bugs in `MealPlanScreen`:
1. "Breakfast" label wraps across two lines (too narrow column).
2. Unused dead space below the "Add to Shopping List" button.
3. Cells cramped horizontally; need more vertical breathing room.

Result: the grid fills the available screen height, meal-type labels never
wrap, and vertical space is used instead of wasted.

## Context

`MealPlanScreen` is now rendered as the tab-2 content inside `CalendarScreen`
(Plan 41/42 work). It receives `fillMaxSize` from CalendarScreen's layout, so
expanding cells to fill height is straightforward.

Wave 2 plan -- exclusively owns `ui/mealplan/MealPlanScreen.kt`. No conflicts.

## Seam contract

**Consumes:** `CalendarScreen` tab-2 slot (fills remaining height after header)

**Produces:** no API changes; pure layout rewrite of `MealPlanScreen`

## Tasks

### Task 1 - Read MealPlanScreen

Read `android/app/src/main/java/org/greensidegaming/chalkboard/ui/mealplan/MealPlanScreen.kt`
to understand current structure before editing.

### Task 2 - Fix meal-type label column width

The "Breakfast", "Lunch", "Dinner", "Snack" labels are in a fixed-width
column that is too narrow. Replace the fixed `width()` modifier with
`wrapContentWidth()` + `widthIn(min = 80.dp)` so labels never wrap.

If labels are in a `LazyColumn` row or a `Row` inside a `Column`, ensure the
label `Text` uses `softWrap = false` and the column width adapts:

```kotlin
Text(
    text = mealType,
    softWrap = false,
    modifier = Modifier.widthIn(min = 80.dp).wrapContentWidth(),
)
```

### Task 3 - Expand cells vertically, fill screen height

Replace any fixed `height()` on meal rows with `weight(1f)` so rows share
available height equally. Wrap the row list in a `Column(modifier =
Modifier.fillMaxSize())` so the total height fills the slot CalendarScreen
provides.

Pattern:

```kotlin
Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
    mealTypes.forEach { type ->
        MealRow(
            type = type,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }
}
```

If the list is a `LazyColumn`, switch to a plain `Column` with `weight(1f)`
rows -- `LazyColumn` does not support `weight` children and will fail at
runtime. Four meal types do not need lazy loading.

### Task 4 - Remove dead space below shopping button

Move "Add to Shopping List" button inside the Column above, pinned to
the bottom of the last row rather than floating outside the grid. If the
button is currently below the grid in a separate `Spacer` + button block,
remove that block and add the button as the last child of the Column with
`Modifier.padding(top = 8.dp, bottom = 12.dp)`.

### Task 5 - Build + test

```
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
```

Manual verification:
- All four meal-type labels visible on one line, no wrapping
- Meal rows fill screen height with roughly equal vertical space
- No dead space below the shopping button
- Works in both portrait and landscape orientations

## File ownership

Exclusive (Wave 2): `ui/mealplan/MealPlanScreen.kt`
