# Plan ios-01: App shell, theme, networking, auth

**Wave:** 1
**Consumes:** design tokens from `Family App Documentation Review/The Chalkboard
v2.dc.html` and `android/.../ui/theme/**`; `/v1/households`, `/v1/auth/login`,
`/v1/auth/logout`, `/v1/invites`, `/v1/invites/accept` (canonical:
`data/remote/AuthDtos.kt` + `internal/httpapi/auth_handlers.go`).
**Produces:** Xcode project; SwiftUI theme; `ApiClient` (URLSession + Codable)
with bearer-token injection; Keychain-backed token store; login/signup/
accept-invite screens; a root shell with the 5-tab nav placeholder.
**Owns exclusively:** `ios/Chalkboard.xcodeproj`, `ios/App/**`, `ios/Theme/**`,
`ios/Networking/**`, `ios/Auth/**`.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Stand up the iOS app to the point where a user can sign up / log in / accept an
invite against the live backend, with the theme and tab shell in place.

## Architecture / tech stack

Swift + SwiftUI. GRDB added via SPM now (used in ios-02). Networking via
URLSession + Codable. Token in Keychain. Base URL configurable (dev =
`http://localhost:8080`, matching the Android `10.0.2.2` emulator mapping).

## Steps

- [ ] Create `ios/Chalkboard.xcodeproj` (SwiftUI app, iOS 16+). Add SPM deps:
  GRDB.swift. Add `ios/README.md`.
- [ ] Theme: `ios/Theme/Color.swift` (ChalkPurple/Ink/Cream/Error... mirroring
  `android/.../ui/theme/Color.kt`), `Typography.swift` (bundle Nunito + Caveat
  from `android/.../res/font/`), `Shape.swift`, 44pt min tap target.
- [ ] `ios/Networking/ApiClient.swift`: async request builder, base URL,
  `Authorization: Bearer` from the token store, JSON encode/decode with the
  snake_case key strategy matching the Go tags.
- [ ] `ios/Networking/AuthDtos.swift`: Codable structs matching
  `data/remote/AuthDtos.kt` (SignupRequest, LoginRequest, AuthResponse,
  CreateInviteRequest, InviteResponse, AcceptInviteRequest).
- [ ] `ios/Auth/TokenStore.swift`: Keychain read/write for token + userId +
  householdID (mirror `data/auth/TokenStore.kt`).
- [ ] `ios/Auth/AuthViewModel.swift` + `LoginView`, `SignupView`,
  `AcceptInviteView` (mirror `ui/auth/`). Wire to `ApiClient`.
- [ ] `ios/App/ChalkboardApp.swift` + `RootView`: show auth flow when logged
  out, a 5-tab `TabView` placeholder when logged in.
- [ ] XCTest: `ApiClient` builds correct headers/body; `TokenStore` round-trips
  via a Keychain stub.

## Verify

```bash
cd ios && xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

Manual: run the backend (`docker compose up`), sign up on the simulator,
confirm a session token is stored and the tab shell appears.

## Self-review

- DTO fields match the Go JSON tags exactly (snake_case).
- Token in Keychain, never `UserDefaults`.
- No feature logic here; this is shell + auth only.
- Theme values match the prototype, not approximations.
