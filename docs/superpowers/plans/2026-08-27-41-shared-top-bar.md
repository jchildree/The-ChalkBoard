# Plan 41 - Shared ChalkTopBar

## Goal

Introduce a single `ChalkTopBar` composable that carries the Chalky (C)
button, Settings gear, and Logout action. Roll it out to every Android
screen except Login, Chalky, and Settings (which manage their own chrome).

## Context

Chalky, Settings, and Logout currently appear only on the Home screen top
row. Every other screen (subpages, detail views, form screens) lacks them.
ADR-0002 designates this as Wave 1 -- it lands alone to avoid file
conflicts with Wave 2 plans.

## Seam contract

**Produces:**
- `ui/components/ChalkTopBar.kt` -- new shared composable
- All in-scope screens adopt `ChalkTopBar`; each exposes `onOpenChalky`,
  `onOpenSettings`, `onLogout` callbacks threaded from `AppShell`

**Consumes:**
- Existing `ChalkPurple`, `MinTapTarget`, `ChalkPurpleText` theme tokens
- `navController` in `AppShell` for callback wiring

## Tasks

### Task 1 - Create ChalkTopBar composable

File: `android/app/src/main/java/org/greensidegaming/chalkboard/ui/components/ChalkTopBar.kt`

```kotlin
@Composable
fun ChalkTopBar(
    title: String,
    onOpenChalky: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
)
```

Layout (single `Row`, `fillMaxWidth`, `heightIn(min = MinTapTarget)`,
horizontal padding 18.dp):

- If `onBack != null`: a `<` text button at start (44dp tap target)
- `Text(title)` with `weight(1f)` and `headlineMedium` style, `color = ChalkInk`
- `Row` (trailing cluster, `spacedBy(4.dp)`):
  - C button: 44dp circle, `ChalkPurple` bg, "C" white ExtraBold, calls `onOpenChalky`
  - Gear button: 44dp circle, `ChalkPurple` bg, `Icons.Filled.Settings` white, calls `onOpenSettings`
  - "Log out" `Text`, `labelSmall`, `ChalkPurple`, `padding(start = 8.dp)`, calls `onLogout`

Semantic `contentDescription` on C button: "Ask Chalky".
Semantic `contentDescription` on gear: "Settings".

### Task 2 - Thread callbacks through AppShell

In `AppShell.kt`, define a top-level lambda set once:

```kotlin
val chalkyNav = { navController.navigate("chalky") }
val settingsNav = { navController.navigate("settings") }
```

Pass these plus `onLogout` into every composable that receives them. The
existing `HomeScreen` call already has `onOpenChalky` and `onOpenSettings`;
update its topbar to use `ChalkTopBar` instead of its inline `Row`.

### Task 3 - Update HomeScreen

Remove the hand-rolled topbar `Row` (lines 91-145 in current
`HomeScreen.kt`) and replace with:

```kotlin
ChalkTopBar(
    title = greeting,
    onOpenChalky = onOpenChalky,
    onOpenSettings = onOpenSettings,
    onLogout = onLogout,
)
```

Import `org.greensidegaming.chalkboard.ui.components.ChalkTopBar`.

Remove now-unused imports: `Icons.Filled.Settings`, `semantics`,
`contentDescription`.

### Task 4 - Update InboxScreen (Family)

Add params:

```kotlin
fun InboxScreen(
    onOpenProjects: () -> Unit,
    onOpenChalky: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
)
```

Replace the inline title `Column` ("Family" / "Family hub") with:

```kotlin
ChalkTopBar(title = "Family", onOpenChalky = ..., onOpenSettings = ..., onLogout = ...)
```

Keep `ProjectCard` and `ChalkyCard` below the top bar.

Update `AppShell.kt` `InboxScreen` call to pass the new params.

### Task 5 - Update CalendarScreen

Add `onOpenChalky`, `onOpenSettings`, `onLogout` params.
Replace inline `Text("Calendar", headlineMedium)` with `ChalkTopBar`.

The header `Column` in the restructured CalendarScreen becomes:

```kotlin
Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 0.dp)) {
    ChalkTopBar(title = "Calendar", ...)
    Spacer(Modifier.height(8.dp))
    SegmentedControl(...)
}
```

Update `AppShell.kt` call.

### Task 6 - Update CookbookScreen

`CookbookScreen` lives inside a `Column` wrapper in `AppShell` that prefixes
"Shopping list >". Add `onOpenChalky`, `onOpenSettings`, `onLogout` params to
`CookbookScreen`. At the top of `CookbookScreen` content, insert:

```kotlin
ChalkTopBar(title = "Cookbook", onOpenChalky = ..., onOpenSettings = ..., onLogout = ...)
```

Remove the "Shopping list >" text from the `AppShell` wrapper `Column` --
move it inside `CookbookScreen` below the top bar.

Update `AppShell.kt` call.

### Task 7 - Update HealthScreen

Add params + insert `ChalkTopBar(title = "Health", ...)` at top of screen.
Update `AppShell.kt` call.

### Task 8 - Update sub-screens (back button variant)

Screens that push onto the back stack need `ChalkTopBar` with `onBack` set.

- `ProjectsScreen`: replace `< Back` text with `ChalkTopBar(title = "Projects", onBack = onBack, ...)`
- `RandomizerScreen`: same pattern, title = "Spin for Tonight"
- `ShoppingScreen`: title = "Shopping List"
- `ImportRecipeScreen`: title = "Import Recipe"
- `AppointmentDetail` in `CalendarScreen.kt`: already has `< Back` text,
  replace with `ChalkTopBar(title = event.title, onBack = onBack, ...)`

Each of these receives `onOpenChalky`, `onOpenSettings`, `onLogout`
threaded from the `AppShell` composable call site.

Update `AppShell.kt` to pass all three callbacks into every `composable {}`
block that renders an in-scope screen.

### Task 9 - Build + test

```
./gradlew :app:compileDebugKotlin   # zero errors
./gradlew :app:testDebugUnitTest    # green
```

Manually verify:
- Home, Family, Calendar, Cookbook, Health tabs all show C + gear + logout
- ProjectsScreen, RandomizerScreen, ShoppingScreen show back + C + gear + logout
- Settings, Chalky screens do NOT show the top bar cluster (they have their own chrome)

## File ownership

Exclusive: `ui/components/ChalkTopBar.kt` (new), `ui/AppShell.kt`,
`ui/home/HomeScreen.kt`, `ui/inbox/InboxScreen.kt`,
`ui/calendar/CalendarScreen.kt`, `ui/cookbook/CookbookScreen.kt`,
`ui/health/HealthScreen.kt`, `ui/projects/ProjectsScreen.kt`,
`ui/randomizer/RandomizerScreen.kt`, `ui/shopping/ShoppingScreen.kt`,
`ui/cookbook/ImportRecipeScreen.kt`

Wave 2 plans must not touch any of these files until Plan 41 is committed.
