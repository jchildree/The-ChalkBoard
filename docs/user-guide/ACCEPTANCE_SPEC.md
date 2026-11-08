# The Chalkboard - Acceptance Spec (Free Tier, Android)

Status: draft 2 (criteria re-verified against code on 2026-11-05)
Scope: Android client plus Go API, household on the **Free** plan.
Out of scope: ChalkBoard Plus features, iOS (unbuilt), Play Billing purchase.
Sources: ADR-0001 to ADR-0004, plans 01-46, orchestration status, code.

Test status column key: `T` = automated test exists or plan reports compile/unit
green; `M` = manual check on device/emulator needed; `K` = needs API key or
external account; `F` = **known failing or not implemented** (verified in code).

## 1. Problem and goals

Families juggle meals, calendars, shopping, chores, and health across many
apps. The Chalkboard gives one household one shared, offline-first app.

Goals (free tier):

- G1. A household can be created and joined by invite in under 3 minutes.
- G2. Every core flow works offline and syncs without data loss on reconnect.
- G3. A family can plan a week of dinners and get a grouped shopping list.
- G4. A member never sees another household's data.
- G5. Kids can ask; adults decide.

## 2. Non-goals (this spec)

- ChalkBoard Plus: community catalog, purchase flow, cross-device timer push
  (ADR-0004 is "Proposed" only).
- Health goal tracking (Goals tab is a stub by design, ADR-0002).
- iOS verification (code exists, never built).
- Linked documents on appointments (Plan 06 deferred).

## 3. Free vs Plus boundary

Decision (2026-11-05, product owner): Chalky chat and the AI import fallback
are **Plus only**. ADR-0001 stands as written.

| Capability | Free (target) | Current code |
|------------|---------------|--------------|
| Tabs, cookbook, meal plan, shopping, health, projects | Yes | Yes |
| URL import from sites with structured recipe data | Yes | Yes |
| URL import AI fallback (sites without structured data) | **No** | **Not gated (F)** |
| Chalky chat (C button, Ask Chalky) | **No** | **Not gated (F)** |
| Receipt OCR | Yes (see OD-6) | Not gated |
| Community list / publish / clone | **No** (403) | Gated, correct |

Implementation gap: `handleChalkyChat` and `handleImportRecipe` never check the
entitlement. Both need the same `plan == plus && status == active` check that
community routes use, plus client UI for the locked state. Criteria
AC-FREE-05 to AC-FREE-09 fail until that ships.

## 4. Acceptance criteria

Format: ID, Given/When/Then, status.

### 4.1 Accounts and households

- **AC-AUTH-01** Given a new user, when they submit household name, name,
  email, valid password on Create account, then a household and an admin
  account exist and the Home tab opens. `T,M`
- **AC-AUTH-02** Given an existing email, when someone signs up with it,
  then an error shows and no second account is created. `M`
- **AC-AUTH-03** Given an adult creates an invite (role adult or kid), when a
  new user enters the code with name, email, password, then they join that
  household with that role. `T,M`
- **AC-AUTH-04** Given an expired (older than 7 days) or used invite code, when
  entered, then join fails with a clear message. `T,M`
- **AC-AUTH-05** Given valid credentials, when the user logs in, then Home
  opens; given wrong credentials, then an error shows and no session starts. `T`
- **AC-AUTH-06** Given a logged-in user, when they tap Logout, then the
  session ends server-side and the welcome screen shows. `M`
- **AC-AUTH-07** Given more than 10 auth attempts per minute from one client
  address, then further attempts are rejected until the window passes. `T`
- **AC-AUTH-08** Dev admin login is absent from release builds. `M`

### 4.2 Roles

- **AC-ROLE-01** Given a kid, when they call invite creation, then the server
  rejects it (rank kid < adult). `T`
- **AC-ROLE-02** Given an adult, when they create an invite with role other
  than adult or kid, then the server returns 400 invalid role. `T`
- **AC-ROLE-03** `F` Given a kid, when they open Family, then they can submit a
  request but see no Approve/Decline. Current: the Android client has no role
  awareness and shows Approve/Decline to everyone.
- **AC-ROLE-05** `F` Given a kid token, when the requests sync route marks a
  request approved or declined, then the server rejects it. Current: the route
  has no role check, so goal G5 (kids ask, adults decide) is not enforced.
- **AC-ROLE-04** Given an adult on a Free household, when they call
  entitlement verify, then it is rejected unless they are admin. `T`

### 4.3 Navigation and shell

- **AC-NAV-01** Five bottom tabs: Home, Family, Cookbook, Calendar, Health. `M`
- **AC-NAV-02** Every screen except Settings, Chalky, and login shows the C
  button, gear, and Logout; sub-screens also show Back. `M`
- **AC-NAV-03** Given the user is on a tab, when they tap that same tab, then
  it pops to the tab root. `M`
- **AC-NAV-04** Settings and Chalky screens do not show the top-bar cluster. `M`
- **AC-NAV-05** No tap target is smaller than 44 dp. `M`

### 4.4 Home

- **AC-HOME-01** Given a planned dinner with a linked recipe, when the user
  taps View recipe, then that recipe's detail opens with content (not blank
  or popped back). `M` (ADR-0003 regression)
- **AC-HOME-02** Given a dinner with no recipe id, then View recipe is hidden. `M`
- **AC-HOME-03** Quick actions route: scan receipt and add doc to Family,
  add task, plan meal, add event to Calendar. `M`
- **AC-HOME-04** `F` Given tips are on, the tip card shows a real, current tip;
  given off in Settings, it is hidden. Current: the card text is a hardcoded
  sample ("3 warranties expire in the next 30 days..."). Replace with real
  data or remove before release.
- **AC-HOME-05** Reminders banner shows low-stock pantry items and pending
  requests; combined count is capped. `T,M` Chores and warranties are not
  wired to data yet (`buildReminders` handles pantry and requests only).

### 4.5 Family: requests

- **AC-REQ-01** Given any member, when they submit a request with title and
  name, then it appears for adults on all household devices. `T`
- **AC-REQ-02** Given an adult, when they Approve or Decline, then status
  updates everywhere. `T,M`
- **AC-REQ-03** Given offline, when a request is made, then it queues and
  syncs on reconnect. `M`

### 4.6 Family: receipt scan and pantry

- **AC-OCR-01** Given a legible receipt photo, when scanned, then line items
  appear on Confirm receipt items. `K,M`
- **AC-OCR-02** Given an unreadable image, then the message "Chalky could not
  read any items from that image." shows and nothing is added. `M`
- **AC-OCR-03** Given confirmed items, when Add to pantry is tapped, then
  pantry quantities increase. `T,M`
- **AC-OCR-04** Manual add: name, category, quantity create a pantry row. `M`
- **AC-OCR-05** Given a recorded price, pantry rows show "usually $X". The
  "at <store>" part appears only when a store is stored; the confirm screen
  does not capture one yet. `T`
- **AC-OCR-06** Given no connection, scan shows "Could not reach server. Try
  again." and the app stays usable. `M`

### 4.7 Projects

- **AC-PROJ-01** Add a project with title and optional YYYY-MM-DD dates; it
  persists and syncs. `T,M`
- **AC-PROJ-02** Empty state reads "No project yet." `M`
- **AC-PROJ-03** Invalid date format is rejected. `M`

### 4.8 Cookbook

- **AC-COOK-01** Fresh install shows about 31 seeded recipes with Cooklang
  source and canonical allergen names (milk, egg, peanut, tree_nut, soy,
  wheat, fish, shellfish, sesame). `T,M`
- **AC-COOK-02** Existing installs do not re-seed (one-time flag). `M`
- **AC-COOK-03** Add recipe with title, minutes, cuisine, protein,
  ingredients, steps, allergens saves, shows, and syncs. `T,M`
- **AC-COOK-04** Edit and Delete work and sync (last write wins). `M`
- **AC-COOK-05** Given household avoids an allergen, when Hide recipes with
  avoided allergens is on, then matching recipes are hidden; when off, they
  show with a warning. `T,M`
- **AC-COOK-06** Allergen avoid-list syncs across devices. `T`
- **AC-COOK-07** Recipe detail shows Ingredients, Cookware, Timers, Steps,
  and scales quantities by servings. `T,M`
- **AC-COOK-08** Export Cookbook returns a PDF. `M`
- **AC-COOK-09** Pasting a URL with JSON-LD recipe data imports without AI. `T,M`
- **AC-COOK-10** Given a Plus household, pasting a URL without structured data
  uses the AI fallback and imports or shows a clear failure. `K,M` Free
  behavior is AC-FREE-06.
- **AC-COOK-11** Given a likely duplicate, then Similar recipes found offers
  View existing or Keep mine; nothing is blocked or deleted automatically. `T,M`
- **AC-COOK-12** Import offline fails with a clear message. `M`

### 4.9 Cook mode and timers

- **AC-TIME-01** Steps mentioning a duration (for example "10 minutes")
  show a timer button; steps without do not. `T`
- **AC-TIME-02** Multiple timers in one step run sequentially. `T,M`
- **AC-TIME-03** When a timer ends, a system notification fires on this
  device. `M`
- **AC-TIME-04** Reset timers clears all running timers. `M`
- **AC-TIME-05** Closing the app resets timers (documented behavior). `M`
- **AC-TIME-06** Prev and next move between steps; "No steps yet." for
  recipes with none. `M`

### 4.10 Dinner randomizer

- **AC-RAND-01** Spin or shake picks a recipe matching cuisine, protein, time
  filters. `M`
- **AC-RAND-02** With no recipes, shows "Add some recipes first, then come
  back to spin for dinner." `M`

### 4.11 Meal plan and shopping

- **AC-MEAL-01** Calendar > Meal Plan fills the screen; meal labels do not
  wrap (Breakfast on one line). `M`
- **AC-MEAL-02** Pick a recipe for a cell; it persists and syncs. `T,M`
- **AC-SHOP-01** Add to Shopping List builds a list from planned meals using
  the household's aisles (not defaults). `T`
- **AC-SHOP-02** Recipes mode and Calendar mode (Start/End range) both
  build a combined list; duplicates merge with unit-aware totals. `T,M`
- **AC-SHOP-03** Scale multiplies quantities. `T`
- **AC-SHOP-04** Items covered by pantry are crossed out; if all covered,
  "Nothing to buy." shows. `T,M`
- **AC-SHOP-05** With nothing selected, "Add recipes first to build a list."
  shows. `M`
- **AC-SHOP-06** Aisle grouping can be changed and persists per household. `T`

### 4.12 Calendar and tasks

- **AC-CAL-01** Add event with title, start, end saves and syncs. `T,M`
- **AC-CAL-02** `F` Given overlapping events, higher priority keeps its slot,
  the lower one moves, and it is listed under AUTO-SHIFTED with a notice.
  Current: the AUTO-SHIFTED label, the `auto_shifted` flag, and its sync exist,
  but no code that detects overlaps and sets the flag was found. Plan 06 was
  marked "dropped (already shipped)". Verify on device; likely missing.
- **AC-CAL-03** Appointment type stores provider, driver, prep notes. `M`
- **AC-CAL-04** Connect Google Calendar completes OAuth and status shows
  connected; errors show a failed state, not a crash. `K,M`
- **AC-CAL-05** Add a task from REMINDERS; it persists and syncs. `T,M`
- **AC-CAL-06** Empty state: "No events yet." `M`

### 4.13 Health

- **AC-HLTH-01** Health has five segments: Weight, Walks, Workouts, Stats,
  Goals; each shows only its content. `M`
- **AC-HLTH-02** Log weight stores an entry, lists it, and syncs;
  empty state "No weigh-ins yet." `T,M`
- **AC-HLTH-03** Start GPS walk asks for location permission; Stop walk logs
  a walk with GPS distance in miles and updates the streak. `M`
- **AC-HLTH-04** Denied location permission leaves the app usable and
  explains why walk tracking is off. `M`
- **AC-HLTH-05** Workout generator produces a workout for chosen equipment;
  Swap replaces one exercise without regenerating the rest. `T,M`
- **AC-HLTH-06** Stats Refresh pulls latest steps from the server. `M`
- **AC-HLTH-07** Goals shows "Goals coming soon" (stub accepted for this
  release). `M`

### 4.14 Chalky (Plus)

- **AC-CHAL-01** Given a Plus household, opening Chalky shows the greeting and a
  question returns a reply using household context. `K,M`
- **AC-CHAL-02** Offline or server error shows a message, not a crash. `M`
- **AC-CHAL-03** Chalky never exposes another household's data. `T`

### 4.15 Settings

- **AC-SET-01** Chalky tips toggle persists. `M`
- **AC-SET-02** Plan shows Free for a household with no entitlement row. `T`
- **AC-SET-03** Allergen list edits sync. `T`

### 4.16 Sync, offline, and isolation

- **AC-SYNC-01** Given offline edits on two devices to different rows, when
  both reconnect, then both changes persist. `T,M`
- **AC-SYNC-02** Given offline edits to the same row, then the latest write
  wins on both devices. `T`
- **AC-SYNC-03** Given household A and B, when A's token queries any sync
  route, then no B rows return (row-level security). `T`
- **AC-SYNC-04** Without a token, protected routes return 401. `T`

### 4.17 Free-tier boundary

- **AC-FREE-01** Given a Free household, when the user opens Import >
  Community, then "Community recipes require ChalkBoard Plus" and Upgrade to
  Plus show, and no catalog loads. `M`
- **AC-FREE-02** Given a Free household, when community list, publish, or
  clone is called directly, then the API returns 403. `T`
- **AC-FREE-03** Share with Community is unavailable or blocked on Free. `M`
- **AC-FREE-04** Upgrade to Plus does not crash; purchase flow is a known
  stub. `M`
- **AC-FREE-05** `F` Given a Free household, when the chat route is called
  directly, then the API returns 403. Current: it replies.
- **AC-FREE-06** `F` Given a Free household, when a URL without structured
  data is imported, then the AI fallback is not called and the user sees a
  message that this site needs Plus. Current: the fallback runs.
- **AC-FREE-07** `F` Given a Free household, when the user taps the C button
  or Ask Chalky, then a locked state with Upgrade to Plus shows instead of the
  chat. Current: chat opens.
- **AC-FREE-08** Given a Free household, URL import from a site with
  structured recipe data still works. `T,M`
- **AC-FREE-09** `F` Given a Plus household, Chalky and the AI fallback work
  as in AC-CHAL-01 and AC-COOK-10 (regression guard for the new gate).

### 4.18 Operations (non-functional)

- **AC-OPS-01** `/healthz` returns 200; `/readyz` reflects database
  readiness. `T`
- **AC-OPS-02** Backend CI runs gofmt, vet, build, and Postgres-backed tests
  green. `T`
- **AC-OPS-03** `./gradlew :app:compileDebugKotlin` and
  `:app:testDebugUnitTest` pass. `T`
- **AC-OPS-04** Nightly off-box Postgres backup runs and a restore has been
  rehearsed once. `M`

## 5. Success metrics (free tier, first 30 days of family use)

| Metric | Target | How measured |
|--------|--------|--------------|
| Household setup completed | 90% of started signups | signup vs first Home view |
| Weekly active members per household | 2 or more | session logs |
| Weeks with at least 3 planned dinners | 50% of active households | meal plan rows |
| Sync failures | under 1% of sync calls | API logs |
| Crash-free sessions | 99% | crash reporting (not yet installed) |

Targets confirmed by the product owner on 2026-11-05.

## 6. Open questions

| # | Question | Owner |
|---|----------|-------|
| OD-1 | Resolved 2026-11-05: Chalky and AI fallback are Plus only. Engineering to implement the gate (AC-FREE-05 to 09). | Done |
| OD-2 | Rate limits or daily caps on Chalky for Plus (cost control)? | Product, engineering |
| OD-3 | Should existing installs get the 15 new seed recipes (ADR-0003 says no)? | Product |
| OD-4 | Crash and analytics tooling for metrics in section 5? | Engineering |
| OD-6 | Receipt OCR also calls the AI client. Plus only, or free with a daily cap? | Product |
| OD-5 | Kid account limits beyond requests (for example hide Health weight)? | Product |

## 7. Suggested test order

1. Automated: backend CI, Gradle compile and unit tests (AC-OPS).
2. Isolation and auth on API (AC-SYNC-03, AC-AUTH, AC-ROLE).
3. Device pass by area in section 4 order, two devices for sync cases.
4. `K` cases with a real API key and Google account.

## 8. Verification log (2026-11-05)

Checked against code, not on a device:

| Claim | Result |
|-------|--------|
| Community routes gated for Plus | Confirmed (3 routes) |
| Chalky and import gated | **Not gated** (decision made; gap logged) |
| Invite TTL 7 days, used/expired rejected | Confirmed |
| Auth rate limit | Confirmed, 10 per minute per address |
| Dev admin login debug-only | Confirmed (`BuildConfig.DEBUG`) |
| Kid cannot approve | **False** in client and server |
| Home tip card is real data | **False**, hardcoded sample |
| Reminders include chores, warranties | **False**, pantry and requests only |
| Auto-shift on calendar conflict | **Not found**, flag and label only |
| Price memory shows store | Partly, store not captured yet |
