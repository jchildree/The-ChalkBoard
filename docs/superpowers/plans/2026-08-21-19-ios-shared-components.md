# Plan 19: iOS shared UI components + app shell

**Wave:** 1 (parallel with Plan 20)
**Consumes:** existing theme (`ios/Theme/Color.swift`, `Typography.swift`,
`Shape.swift`).
**Produces:** `ChalkButton`, `ChalkSecondaryButton`, `ChalkTextField`,
`ChalkCard`, `ChalkBadge`, `ScreenScaffold` (SwiftUI); `AppShell` tab container
with the 5 primary tabs; finalized type scale matching Android exactly.
**Owns exclusively:** `ios/Components/**`, `ios/Theme/**`, `ios/App/AppShell.swift`.

## Goal

Give every feature screen the same reusable building blocks the Android app has
in `ui/components/ChalkComponents.kt`, so Wave 2 screens are 1:1 ports. Finalize
the theme type scale (the current `Typography.swift` is a rough stub) to the
exact Android values. Provide the tab container `AppShell` used by the final
wiring plan.

## Architecture / tech stack

SwiftUI, iOS 16+. Components are stateless views taking value + closures,
mirroring the Compose signatures. No new dependencies.

## Reference (mirror these)

- `android/.../ui/components/ChalkComponents.kt:46-192` (the six components).
- `android/.../ui/theme/Type.kt` type scale (headlineMedium 24/28 -0.4,
  titleLarge 21/26 -0.3, titleMedium 17/22 -0.2, labelLarge 17/20, bodyLarge
  15/22, bodyMedium 14/20, bodySmall 13/18, labelSmall 12/16; Caveat 44/48).
- `android/.../ui/AppShell.kt:45-132` (tab enum + scaffold).

## Tasks

### Task 1: Finalize the type scale

- [ ] Rewrite `ios/Theme/Typography.swift` so `ChalkText` exposes the full
  Android scale as named `Font`s (`headlineMedium`, `titleLarge`, `titleMedium`,
  `labelLarge`, `bodyLarge`, `bodyMedium`, `bodySmall`, `labelSmall`, `display`,
  `navLabel`). Keep the `ChalkFont.nunito(_:weight:)`/`caveat(_:)` helpers.
- [ ] Nunito body/label weights are ExtraBold on Android; map to `.heavy` on the
  custom font (variable ttf), Caveat display to `.bold`.

### Task 2: Buttons

- [ ] `ios/Components/ChalkButton.swift` - primary gradient button (PurpleLight
  -> Purple), min height 56, corner `ChalkShape.cornerPill`, `loading` shows
  `ProgressView`, `enabled` flag. Signature:
  `ChalkButton(_ title: String, loading: Bool = false, enabled: Bool = true, action: () -> Void)`.
- [ ] `ChalkSecondaryButton` - outlined, min height 52, `ChalkShape.cornerLarge`.

### Task 3: Inputs, card, badge

- [ ] `ios/Components/ChalkTextField.swift` -
  `ChalkTextField(_ label: String, text: Binding<String>, secure: Bool = false, keyboard: UIKeyboardType = .default)`
  with the input background/border styling from the existing `AuthFlow.Field`.
- [ ] `ios/Components/ChalkCard.swift` - `ChalkCard { content }` white surface,
  medium corner, 1pt border, subtle shadow, 16pt padding.
- [ ] `ios/Components/ChalkBadge.swift` -
  `ChalkBadge(_ text: String, container: Color = ChalkColors...)` pill.

### Task 4: Screen scaffold + tab shell

- [ ] `ios/Components/ScreenScaffold.swift` -
  `ScreenScaffold(title: String? = nil, scrollable: Bool = false) { content }`
  centered column, 24pt h-padding, optional Caveat title, IME padding.
- [ ] `ios/App/AppShell.swift` - `AppShell` with a `Tab` enum
  (home/inbox/cookbook/calendar/health) and a `TabView`. Each tab renders a
  slot view passed in by the wiring plan via a struct of closures
  (`AppShellDestinations`), so `AppShell` has NO dependency on feature screens.

```swift
struct AppShellDestinations {
    let home: () -> AnyView
    let inbox: () -> AnyView
    let cookbook: () -> AnyView
    let calendar: () -> AnyView
    let health: () -> AnyView
}
```

### Task 5: Component preview harness + tests

- [ ] Add `#Preview` blocks for each component.
- [ ] `ios/Tests/ComponentSmokeTests.swift` - construct each component in a
  `UIHostingController` and assert non-nil (compile-level smoke).

## Verify

```bash
cd ios && xcodegen generate
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' build
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-Review

- Component signatures match the Compose ones closely enough for 1:1 ports.
- `AppShell` references no feature type (closure slots only) - keeps Wave 2
  disjoint.
- Type scale values equal Android's, not approximations.
- Windows caveat: authored blind; a Mac run is the real verify.
