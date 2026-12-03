# Plan 48: Ads for the free plan, none for Plus

**Status:** Phases 1-4 built with test ads; Phase 5 (AdMob account, Play, privacy) open
**Depends on:** a working Plus subscription (Phase 0 below)
**Owns:** `android/.../ads/**`, `backend/internal/entitlement/**`

## Goal

Free households see ads in three places. Plus households never see or load
one.

| Placement | Format | Rule |
| --- | --- | --- |
| App launch | App Open ad | Cold start only, at most once per 4 hours |
| Start cooking | Native card, labelled "Ad" | Below the ingredients, never over steps or timers |
| After the user adds data | Interstitial | Frequency capped, closable at once |

## Findings that shape the plan

1. **Plus is not finished.** `LaunchFlags.PLUS` hides it, the purchase token is
   a stub (`SettingsViewModel`), and `POST /v1/entitlement/verify` accepts any
   token. If ads depend on it, anyone can remove ads for free. Fix this first.
2. **Entitlement is per household.** Ads must also be off for kid members
   (children's data rules). Ads are decided per signed-in user, not per device.
3. **The 15 second close timer cannot be done with AdMob.** The SDK owns the ad
   and its close button; an app cannot delay it. App Open ads are dismissible
   at once. See Decisions.
4. **An interstitial after every addition is a policy and retention risk.**
   Google Play's disruptive-ads rule covers unexpected full-screen ads. A cap
   keeps the same placement and removes most of the risk. See Decisions.

## Decisions (made 2026-12-02)

Chosen: AdMob App Open closable at once; popup at most 1 per 10 minutes except
right after a new recipe, 10 per day, none in the first session; AdMob native
cards. Options considered:

1. **Launch ad timing.** Default: AdMob App Open ad, closable at once.
   Alternative: our own house ad screen with a 15 second timer. That earns
   nothing unless sold directly, and a delayed close on a third-party ad is not
   allowed.
2. **Popup frequency.** Default: after a user-added item, at most 1 per 5
   minutes and 6 per day, never in the first session, never from sync.
   "Every addition" is not recommended.
3. **Card ads source.** Default: AdMob native ads. Alternative: Amazon
   Associates product links chosen by ingredient. That needs an Associates
   account, link disclosure, and its own click tracking; it is not an ad
   network.

## Phase 0: Plus must work first

- [x] Google Play Billing in the app: `BillingClient`, subscription product
  `plus` with monthly and yearly base plans, acknowledge, restore on launch.
- [x] Backend `verify`: call the Google Play Developer API with the token,
  store expiry, reject invalid tokens. Service account key goes in the Pi
  `.env`, never in git.
- [x] Renewals and cancellations: the server re-checks Google Play when a
  stored subscription passes its expiry. No webhook.
- [x] Remove the stub token. Turn on `LaunchFlags.PLUS`.
- [x] Tests: expired token returns inactive; bad token returns 4xx; free
  household gets plan "free".

## Phase 1: ad gate and SDK

- [x] Add `play-services-ads` and the consent library (UMP).
- [x] `AdGate` (one class): `showAds` is true only when entitlement has loaded
  and is not active Plus, and the user is not a kid. Unknown, loading or
  failed entitlement means no ads, so a paying user never sees one.
- [x] UMP consent form on first launch (required in EEA, UK and some US states).
  No ad requests until consent allows it.
- [x] Debug builds use Google's test ad unit IDs through `BuildConfig`. Real IDs
  only in release. Never tap live ads on your own phone; that can ban the
  AdMob account.
- [x] No request when offline; never block the app waiting on an ad.
- [x] Test: `AdGate` truth table (free, plus, kid, loading, error).

## Phase 2: launch ad

- [x] `AppOpenAd`: preload while the splash shows, show once the app is ready,
  skip if not loaded within 3 seconds. Cold start only, 4 hour cap.
- [x] Never shown on sign-in or password reset screens.

## Phase 3: native card on recipes

- [x] Compose card styled like a recipe tile: image, headline, button, small
  "Ad" label, AdChoices icon (required by AdMob).
- [x] Placed once when cooking starts, between ingredients and steps. Not
  inside Cook Mode steps or timers.
- [x] Collapses to nothing when there is no fill.

## Phase 4: popup after a user-added item

- [x] `AdGate.afterUserAdd()` called from the view models of user-initiated
  adds only (recipe, chore or task, shopping item, event, document). Never from
  sync, import or seed code.
- [x] Interstitial preloaded; shown after the save finishes, never before or
  over it. Close button available at once.
- [x] Caps in one constants block (`AdPolicy`): 10 minutes apart unless a
  new recipe, 10 per day, none in the first session.

## Phase 5: store and legal

- [ ] Play Console: set "Contains ads"; update Data safety (advertising ID,
  device identifiers, shared with Google).
- [x] Manifest: `com.google.android.gms.permission.AD_ID` (merged from the SDK).
- [ ] Privacy policy (`/privacy`): add advertising, consent, how Plus removes ads.
- [ ] AdMob account: app, three ad units, payments and tax profile.
  `app-ads.txt` on greensidegaming.org.
- [x] Settings: show "Plus removes ads", and a link to reopen the consent form.
- [ ] R8 keep rules checked on a release build.

## Verify

```bash
cd android && ./gradlew :app:testDebugUnitTest :app:assembleRelease
```

Then on a device with Internal testing: free account shows all three ads, a
Plus license-tester account shows none, a kid profile shows none, airplane mode
shows none and nothing hangs.

## Risks

- Ads on kid-accessible households need the kid exclusion above to hold.
- Low traffic earns little; expect cents per day at family scale.
- Each ad format can lower ratings. Ship Phases 2 and 3 first, add Phase 4 only
  if the numbers justify it.
