# Plan 12: Home quick actions, top-right controls, global extra-bold type

**Wave:** 1 (parallel with Plans 13, 14)
**Consumes:** existing nav routes in `ui/AppShell.kt` (`inbox`, `cookbook`,
  `calendar`, `chalky`, `settings`, `randomizer`); `MaterialTheme.typography`
  from `ui/theme/Type.kt`.
**Produces:** working six quick-action buttons wired to nav; a Chalky
  entry-point in the Home top bar next to Settings; `ChalkboardTypography`
  with ExtraBold body/label weights; a nav-only lighter text style applied in
  `AppShell`.
**Owns exclusively:** `android/app/src/main/java/org/greensidegaming/chalkboard/ui/home/**`,
  `android/app/src/main/java/org/greensidegaming/chalkboard/ui/AppShell.kt`,
  `android/app/src/main/java/org/greensidegaming/chalkboard/ui/theme/Type.kt`

## Goal

The Home screen has six quick-action buttons that are inert
(`QuickActionButton` uses `.clickable {}`), and the top bar shows Settings +
Log out but no Chalky entry point. Wire the buttons to real destinations, add
a Chalky control to the top bar, and make all non-navigation text ExtraBold
while keeping the bottom navigation labels at their normal weight.

## Architecture / Tech Stack

Kotlin + Jetpack Compose + Navigation-Compose. Nav happens in
`AppShell.kt` via `navController.navigate(route)`. Home receives its
destinations as lambdas (`onOpenChalky`, `onOpenSettings`, ...). Typography is
centralized in `Type.kt`; every screen reads `MaterialTheme.typography`, so
bumping weights there is global. The bottom `NavigationBar` in `AppShell` is
the only "navigation text" and must be exempted with an explicit lighter
`TextStyle` on its `Text` labels.

## Tasks

### Task 1: Thread quick-action callbacks into HomeScreen

- [ ] In `HomeScreen.kt`, replace the top-level `private val quickActions`
      list of strings with a list of `(label, onClick)` pairs supplied by the
      caller. Add parameters to `HomeScreen`:
      `onScanReceipt`, `onAddDoc`, `onAddTask`, `onPlanMeal`, `onAddEvent`
      (reuse the existing `onOpenChalky` for "Ask Chalky").
- [ ] Change `QuickActionGrid` to accept
      `actions: List<Pair<String, () -> Unit>>` and pass each pair to
      `QuickActionButton`.
- [ ] In `QuickActionButton`, change the signature to
      `(label: String, onClick: () -> Unit, ...)` and replace the
      `// ponytail: inert ...` `.clickable {}` with `.clickable(onClick = onClick)`.

### Task 2: Add a Chalky control to the Home top bar

- [ ] In the top `Row` of `HomeScreen` (currently greeting + Settings +
      Log out), insert a Chalky entry-point before Settings: a circular "C"
      badge (reuse the badge style from `ChalkyCard`, `size(MinTapTarget)`,
      `clip(RoundedCornerShape(50))`, `background(ChalkPurple)`, white "C")
      with `.clickable(onClick = onOpenChalky)` and
      `contentDescription`-style semantics via `Modifier.semantics`.
- [ ] Keep the existing Settings and Log out text controls. Ensure the row
      still fits: wrap the three controls in a `Row` with
      `horizontalArrangement = Arrangement.spacedBy(4.dp)` and let the greeting
      `Column` keep `weight(1f)`.

### Task 3: Wire the callbacks in AppShell

- [ ] In `AppShell.kt`, in the `composable(Tab.HOME.route)` block, pass:
      `onScanReceipt = { navController.navigate(Tab.INBOX.route) }`,
      `onAddDoc = { navController.navigate(Tab.INBOX.route) }`,
      `onAddTask = { navController.navigate(Tab.CALENDAR.route) }`,
      `onPlanMeal = { navController.navigate("randomizer") }`,
      `onAddEvent = { navController.navigate(Tab.CALENDAR.route) }`.
      Keep `onOpenChalky`, `onOpenSettings`, `onOpenProjects`,
      `onOpenRandomizer` as they are.

### Task 4: Make non-navigation text ExtraBold

- [ ] In `Type.kt`, raise the body/label weights in `ChalkboardTypography`
      from `FontWeight.SemiBold` to `FontWeight.ExtraBold` for `bodyLarge`,
      `bodyMedium`, `bodySmall`, `labelSmall` (titles/headline are already
      ExtraBold). Keep the `lineHeight`/`letterSpacing` values already present.
- [ ] Add a `val NavLabelStyle = TextStyle(fontFamily = NunitoFamily,
      fontWeight = FontWeight.SemiBold, fontSize = 12.sp)` to `Type.kt` for the
      bottom-nav exemption.

### Task 5: Exempt the bottom navigation labels

- [ ] In `AppShell.kt`, change the `NavigationBarItem` `label` to
      `Text(tab.label, style = NavLabelStyle)` so nav labels stay at the normal
      (SemiBold) weight while every other screen inherits ExtraBold.

## Verify

- `cd android && ./gradlew.bat :app:compileDebugKotlin` compiles.
- `./gradlew.bat :app:testDebugUnitTest` stays green.
- Manual (user on emulator): tap each of the six Home buttons and confirm it
  navigates (Scan receipt/Add doc -> Inbox, Add task/Add event -> Calendar,
  Plan meal -> Randomizer, Ask Chalky -> Chalky); tap the top-bar "C" ->
  Chalky; confirm bottom-nav labels look lighter than card/body text.

## Self-Review

- Buttons were inert by design (ponytail comment); this plan removes that stub.
- Cook-mode and other screens are untouched; no `AppShell` route added by other
  plans in this wave, so `AppShell.kt` is owned solely here.
- Font change is global-by-construction (central `Type.kt`); the only
  navigation text is the bottom bar, exempted in Task 5.
