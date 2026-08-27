# Plan 26: iOS Settings + RBAC + billing

**Wave:** 2 (parallel with Plans 21-25)
**Consumes:** shared components (Plan 19); `ApiClient` (Plan 11).
**Produces:** `SettingsScreen` + VM; `EntitlementRepository` (GET + verify);
tips pref (`UserDefaults`); StoreKit purchase stub.
**Owns exclusively:** `ios/Features/Settings/**`.

## Goal

Chalkboard Plus card (plan status + subscribe), preferences (Chalky tips toggle),
privacy static text. Reads `GET /v1/entitlement`; subscribe posts a purchase
token to `POST /v1/entitlement/verify` (StoreKit token stubbed, matching the
Android Play Billing stub).

## Reference (mirror these)

- `android/.../ui/settings/SettingsScreen.kt:40-156`, `SettingsViewModel.kt:19-66`.
- `android/.../data/billing/EntitlementDtos.kt:6-20`.

## Tasks

### Task 1: DTOs + repository

- [ ] `EntitlementDtos.swift` - `EntitlementDto(plan,status,updatedTs)` with
  `isActive` (`status == "active"`); `VerifyPurchaseRequest(plan,purchaseToken)`.
- [ ] `EntitlementRepository.swift` - `get() async throws -> EntitlementDto`
  (`GET /v1/entitlement`); `subscribe(plan:token:) async throws -> EntitlementDto`
  (`POST /v1/entitlement/verify`). Add the two `ApiClient` calls here.

### Task 2: Prefs

- [ ] `SettingsPrefs.swift` - `tipsEnabled` in `UserDefaults` +
  `setTipsEnabled(_:)` (mirror Android DataStore pref).

### Task 3: Screen + VM

- [ ] `SettingsViewModel.swift` - load entitlement; `subscribe()` uses a stub
  token `"stub-purchase-token"` (StoreKit 2 real flow deferred, matching Android);
  observe/set tips.
- [ ] `SettingsScreen.swift` - Plus card (status + subscribe button, disabled
  while subscribing), preferences card (tips toggle), privacy card. Back link.

### Task 4: Tests

- [ ] `ios/Tests/SettingsTests.swift` - `EntitlementDto.isActive`;
  `EntitlementRepository.get` decodes a stubbed 200 (StubURLProtocol);
  `subscribe` posts the verify body.

## Verify

```bash
cd ios && xcodegen generate
xcodebuild -scheme Chalkboard -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Self-Review

- Purchase flow stubbed exactly like Android (no real StoreKit yet) - documented.
- Entitlement gating exposed via `EntitlementRepository` for future RBAC use.
- Smallest plan in the wave (under budget) - kept standalone; no adjacent slice
  shares its file boundary.
- Windows caveat: authored blind; Mac run is the real verify.
