# Chalkboard iOS

SwiftUI client mirroring the shipped Android app against the same Go backend.

## Status

UNVERIFIED SCAFFOLD. Authored on Windows where Swift/Xcode cannot build or run.
Nothing here has been compiled or tested. Expect fixups on first build. Plan:
`docs/superpowers/plans/ios/`.

## Build (macOS + Xcode required)

The `.xcodeproj` is generated with XcodeGen (avoids committing an unreadable
`.pbxproj`).

```sh
brew install xcodegen
cd ios
# copy the fonts the theme references
cp ../android/app/src/main/res/font/nunito.ttf Resources/Fonts/
cp ../android/app/src/main/res/font/caveat.ttf Resources/Fonts/
xcodegen generate
open Chalkboard.xcodeproj
```

Then build the `Chalkboard` scheme, or:

```sh
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Backend

Point `ApiClient` at the running Go API. Default dev base URL is
`http://localhost:8080` (works from the iOS Simulator). Bring the backend up
with `docker compose up` from the repo root.

## Layout

- `App/` -- app entry + root shell (auth flow vs 5-tab TabView).
- `Theme/` -- colors, typography, shapes (mirrors `android/.../ui/theme`).
- `Networking/` -- `ApiClient` + auth DTOs (field-matched to the Go handlers).
- `Auth/` -- Keychain token store, auth view model, auth screens.
- `Tests/` -- XCTest.

Subsequent plans (`ios-02+`) add `Store/`, `Sync/`, and `Features/` and extend
`project.yml` sources.
