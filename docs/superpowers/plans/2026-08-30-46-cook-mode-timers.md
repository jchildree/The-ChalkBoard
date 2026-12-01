# Plan 46 - Cook Mode Step Timers

## Goal

Add auto-detected countdown timers to Cook Mode steps. Each step that mentions
a duration gets one or more timer buttons at the bottom of the step card. Timers
run sequentially per step, fire a system notification on completion, and reset
naturally when the app is closed.

## Decisions (from spec interrogation)

- Timer detection: Android regex on rendered step text. No backend change.
- Notification: in-app countdown + `NotificationManager` alarm on finish.
- Multiple timers per step: all detected, sequential (N-1 must complete before N starts).
- Labels: extracted from ~5-word surrounding phrase in step text.
- State: ViewModel in-memory only. App close = reset. "Reset" button clears active sequence.
- Subscriber multi-device push: ADR stub only, not built in this plan.

## Seam contracts (inputs from prior plans)

- `CookModeSheet` signature unchanged: receives `recipe: RecipeEntity` and `steps: List<String>`.
- `CookbookViewModel` owns cook-mode step index state already.
- `ParsedTimerDto` exists (name, seconds, raw) but is recipe-level, not used here.

## Files to create

### `TimerExtractor.kt`
`android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/TimerExtractor.kt`

Pure function, no Android dependencies. Regex scans step text for duration
patterns, returns ordered list of `StepTimer(label, seconds)`.

```
data class StepTimer(val label: String, val seconds: Long)

fun extractTimers(stepText: String): List<StepTimer>
```

Patterns to match (case-insensitive):
- `(\d+)\s*h(?:ours?)?` -> multiply by 3600
- `(\d+)\s*min(?:utes?)?` -> multiply by 60
- `(\d+)\s*sec(?:onds?)?` -> multiply by 1
- Combined: `(\d+)\s*h(?:ours?)?\s*(?:and\s*)?(\d+)\s*min(?:utes?)?`

Label: 5-word window centered on match, stripped of leading/trailing punctuation.
If label is blank or matches only the duration itself, use `"Timer N"` (1-indexed).

### `CookTimerState.kt`
`android/app/src/main/java/org/greensidegaming/chalkboard/ui/cookbook/CookTimerState.kt`

```kotlin
data class CookTimerState(
    val timers: List<StepTimer> = emptyList(),  // timers for current step
    val activeIndex: Int = -1,                  // -1 = none running
    val remainingSeconds: Long = 0L,
    val finished: Boolean = false,
)
```

## Files to modify

### `CookbookViewModel.kt`

Add timer state and control methods:

```kotlin
private val _timerState = MutableStateFlow(CookTimerState())
val timerState: StateFlow<CookTimerState> = _timerState.asStateFlow()

fun loadTimersForStep(stepText: String)   // calls extractTimers, resets state
fun startNextTimer(context: Context)       // activates activeIndex+1, launches coroutine countdown
fun resetTimers()                          // clears all timer state
```

Timer countdown: `viewModelScope.launch` with `while (remaining > 0) { delay(1000); decrement }`.
On finish: emit notification via `NotificationManager`, set `finished = true`, auto-start next
timer if one exists.

### `CookbookScreen.kt` - `CookModeSheet`

1. Collect `timerState` from ViewModel.
2. Call `loadTimersForStep(steps[safeIndex])` via `LaunchedEffect(safeIndex)`.
3. Between the step text card and the Prev/Next row, insert `StepTimerSection`.
4. Pass reset handler to a small "Reset timers" text button (only visible when
   `timerState.activeIndex >= 0 || timerState.finished`).

New composable `StepTimerSection` (private, same file):

```
StepTimerSection(
    state: CookTimerState,
    onStart: () -> Unit,
    onReset: () -> Unit,
)
```

Layout:
- If `timers.isEmpty()` -> render nothing (no layout shift).
- For each timer in `timers`, render a row:
  - Timer label + formatted duration (static, always visible).
  - Status chip: "Waiting" (grey) / "Running MM:SS" (purple, live) / "Done" (green).
  - "Start" button: enabled only if this timer is `activeIndex` or `activeIndex == -1 && index == 0`.
    Sequential: once timer 0 finishes, timer 1 becomes startable.
- "Reset" text button below timer list. Visible only when any timer is active or done.

### `AndroidManifest.xml`

Add permission (Android 13+):
```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
```

Request at runtime in `CookModeSheet` via `rememberLauncherForActivityResult` before
starting first timer. If denied, countdown still runs in-app, notification skipped.

### `ChalkboardApp.kt` or notification helper

Create notification channel `cook_timers` on app startup:
```kotlin
NotificationChannel("cook_timers", "Cooking Timers", NotificationManager.IMPORTANCE_HIGH)
```

## Test additions

### `TimerExtractorTest.kt`
`android/app/src/test/java/org/greensidegaming/chalkboard/data/cookbook/TimerExtractorTest.kt`

Cases:
- "Simmer for 10 minutes until reduced" -> `[StepTimer("Simmer for 10 minutes", 600)]`
- "Sear 3 minutes per side, then rest 10 minutes" -> two timers, 180s and 600s
- "Bake for 1 hour 15 minutes" -> 4500s
- "No duration here" -> empty list
- "Add 2 cups flour" -> empty list (number not followed by time unit)

## ADR stub

Create `docs/superpowers/adrs/0004-subscriber-timer-push.md` with status `Proposed`.
Content: subscriber-tier feature - when a cook-mode timer fires, push notification
to all household devices via FCM. Requires FCM integration, push token storage per
device, and a household-scoped push endpoint on the Go backend. Not in scope for Plan 46.

## Build verification

```
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
```

Manual checks:
- [ ] Step with "10 minutes" shows timer card below step text
- [ ] Step with no duration shows no timer UI
- [ ] Step with two durations shows two timer rows, second locked until first done
- [ ] "Start" launches countdown, MM:SS ticks down live
- [ ] On finish: notification fires ("Timer done: [label]"), next timer auto-activates
- [ ] "Reset" clears all timers back to initial state
- [ ] Navigating Prev/Next clears active timer and loads timers for new step
- [ ] App close + reopen: no active timers (fresh ViewModel)

## Execution order

Single wave. All changes are in cookbook package with no cross-module conflicts.

1. `TimerExtractor.kt` (pure, no deps)
2. `TimerExtractorTest.kt`
3. `CookTimerState.kt`
4. `CookbookViewModel.kt` additions
5. `CookbookScreen.kt` - `CookModeSheet` + `StepTimerSection`
6. `AndroidManifest.xml` permission
7. Notification channel registration
8. ADR-0004 stub
