# The Chalkboard - User Guide

Version: draft 2 (Android, Free plan)
Audience: family members (parents, grown-ups, and kids).
Companion: `ACCEPTANCE_SPEC.md` is the tester's checklist for the same app.

This guide covers everything on the **Free** plan. Items marked **[Coming
soon]** are on screen or planned but not working yet. iPhone support is not
ready, so this guide is for Android.

---

## 1. What The Chalkboard is

One shared home base for your household: meals, calendar, shopping, projects,
health, and a family assistant named Chalky. Everything is tied to a
**household**. Members of one household see the same data; other households
never see it (enforced in the database with row-level security).

The app works **offline first**. You can read and edit without a connection;
changes sync to the server when you are back online.

## 2. Getting started

### 2.1 Create a household (first person)

1. Open the app. On the welcome screen tap **Create an account**.
2. Enter **Household name**, your **Your name**, **Email**, **Password**.
3. Tap **Create account**. You become the household **admin**.

### 2.2 Join a household (everyone else)

1. An adult or admin creates an invite and shares the **invite code**.
2. On the welcome screen tap **Have an invite? Enter code**.
3. Enter **Invite code**, **Your name**, **Email**, **Password**, then tap
   **Join household**.

Invites are tied to a role (adult or kid) and expire after a set time.

### 2.3 Log in later

**Welcome back** screen: **Email**, **Password**, **Log in**. Use
**Back to log in** from the invite screen to return.

> **Dev admin login** appears on debug builds only, for testing. Not for
> family use.

## 3. Roles

| Role  | Can do |
|-------|--------|
| Admin | Everything an adult can, plus manage the household plan. |
| Adult | Use all features, create invites, approve or decline kid requests. |
| Kid   | Use the app and **ask for things**; cannot approve their own requests. |

Roles are enforced on the server, not just hidden in the UI.

## 4. Finding your way around

**Bottom bar - five tabs:**

| Tab      | What is inside |
|----------|----------------|
| Home     | Today dashboard, tonight's dinner, quick actions, reminders |
| Family   | Requests, scan receipts, pantry, family projects, Chalky entry |
| Cookbook | Recipes, import, community, cook mode, shopping list |
| Calendar | Events, tasks/reminders, Meal Plan segment |
| Health   | Weight, Walks, Workouts, Stats, Goals |

**Top bar** (every screen except Settings, Chalky, and login): back button
on sub-screens, the **C** button (open Chalky), the **gear** (Settings), and
**Logout**.

**Tip:** tapping the tab you are already on jumps back to that tab's top
level.

## 5. Home

- **Quick actions:** scan a receipt, add a document, add a task, plan a
  meal, add an event. Each jumps to the right tab.
- **Tonight card:** shows dinner (for example "Tonight - 7:15 dinner").
  **View recipe** opens it in the Cookbook (shown only when the meal has a
  linked recipe). **Swap** picks a different one.
- **What's for dinner? Spin for tonight:** tap, or shake your phone, to pick
  a recipe at random. See section 7.4.
- **Reminders banner:** low-stock pantry items and requests waiting for a
  grown-up.
- **Tip card:** a short family tip. Turn it off in Settings.

## 6. Family tab (Inbox)

### 6.1 Kid requests
- Anyone can tap **+ Ask** (**Ask for something**): say what you want and
  your name, then **Ask**.
- A grown-up taps **Approve** or **Decline**. (Kids: wait for a grown-up.) Approved grocery
  asks can go to the shopping list or **Add to paper pile**.
- Requests sync across devices.

### 6.2 Scan a receipt (OCR)
1. Tap **Scan**, take or pick a photo of a receipt.
2. Chalky reads the line items. Review them on **Confirm receipt items**.
3. Tap **Add to pantry** to restock. If nothing could be read you will see
   "Chalky could not read any items from that image." Try a clearer photo.

You can also add items by hand: **Add pantry item** with **Name**,
**Category**, **Quantity**. Pantry rows can show price memory such as
"usually $X" once a price has been recorded.
Use **-** and **+** to change a count, or tap the number to type one.
The pantry is shared by your household and syncs between members' phones.

### 6.3 Family projects
**Projects** holds larger efforts (for example a backyard remodel) with
steps, supplies, and budget. Tap **Add**, give a title and optional start
and end dates (YYYY-MM-DD).

### 6.4 Ask Chalky
Chalky is part of ChalkBoard Plus. See section 10.

## 7. Cookbook

### 7.1 Browse and search
- A fresh install comes with about 31 starter recipes, written in Cooklang.
- Search by title. Filter by dietary needs.
- **Hide recipes with avoided allergens** uses your household allergy list
  (section 11). Recipes with an avoided allergen show a warning.

### 7.2 Add and edit
- **Add recipe**: **Title**, **Description**, **Minutes**, **Cuisine**,
  **Protein**, **Ingredients** (one per line), **Steps** (one per line),
  **Allergens** (one per line), then **Save**.
- Allergen names are normalized to: milk, egg, peanut, tree_nut, soy, wheat,
  fish, shellfish, sesame.
- **Edit** and **Delete** are on the recipe page.
- **Export Cookbook** makes a PDF of your recipes.
- **In pantry:** a check mark appears beside each ingredient you have enough
  of. Counted items (3 eggs) need that many; measured items (2 cups) need one.

### 7.3 Import
Tap **Import**:
- **From URL**: paste a recipe link. The app reads the site's recipe data.
  Most big recipe sites work. If a site has no readable recipe data, Chalky
  can try, but that needs ChalkBoard Plus. Needs internet.
- **Similar recipes found:** if the import looks like a duplicate you will
  see **View existing** or **Keep mine**. The decision is always yours.
- **Community** recipes (shared by other families) are part of the paid
  ChalkBoard Plus plan. On Free you will see "Community recipes require
  ChalkBoard Plus". Everything else in the Cookbook works.

### 7.4 Dinner randomizer
**What's for dinner?** Filter by **CUISINE**, **PROTEIN**, **TIME**, then
**Spin** or shake the phone. Result appears under **TONIGHT'S PICK**. Needs
at least a few recipes first.

### 7.5 Cook mode
1. Open a recipe and tap **Start**.
2. Move through steps with **Prev** / next. Tabs show **Ingredients**,
   **Cookware**, **Timers**, **Steps**.
3. Any step that mentions a time ("simmer 10 minutes") gets timer buttons.
   Timers in one step run one after another.
4. When a timer ends, your phone shows a notification. **Reset timers**
   clears them.
5. Scale servings at view time; quantities adjust.

Timers live on your phone and stop if you close the app. The alert rings on
the phone that started the timer only.

### 7.6 Meal plan and shopping list
- **Calendar tab > Meal Plan** segment: a grid of days by meal (Breakfast,
  Lunch, Dinner...). Tap a cell and **Pick a recipe**.
- **Add to Shopping List** builds a list for the planned meals.
- **Shopping list** (also reachable from the Cookbook): choose **Recipes**
  or **Calendar** (date range with **Start** / **End**). The server
  combines ingredients across recipes, applies your **Scale**,
  and groups by store aisle. Items you already have in the pantry are
  crossed out. "Nothing to buy." means the pantry covers it.
- **My list:** when you finish shopping, tap **Done shopping - add to
  pantry**. Every item and quantity moves to the pantry and the list is
  cleared.

## 8. Calendar

- **Calendar** segment: **Connect Google Calendar** to sync events both
  ways. A status indicator shows if the link is working.
- **Add event:** **Title**, **Start (HH:MM)**, **End (HH:MM)**, optional
  **High priority**, or mark as **Appointment** with **Provider**,
  **Driver**, **Prep notes**. **Save event**.
- **Conflicts:** when two events overlap, the higher priority event wins and
  the lower one moves. Moved items show under **AUTO-SHIFTED** so nothing
  changes silently.
- **REMINDERS / tasks:** **Add a task**, tap **Add**.

## 9. Health

Five segments: **Weight**, **Walks**, **Workouts**, **Stats**, **Goals**.

- **Weight:** enter **Weight (lb)**, **Log weight**. History lists past
  weigh-ins ("No weigh-ins yet." when empty).
- **Walks:** tap **Start GPS walk**, walk, then **Stop walk**. Distance is
  logged from GPS and counts toward your streak. Allow location permission
  when asked. Walks sync to the server.
- **Workouts:** pick equipment; the app generates a workout. **Swap**
  replaces an exercise you dislike. The generated workout is not stored.
  **Workout log** records workouts you did: name, minutes and notes, then
  **Add workout**. Each entry has **Edit** and **Delete**. The log syncs to
  the server.
- **Stats:** steps and totals. **Refresh** pulls the latest.
- **Goals:** **[Coming soon]** The tab says "Goals coming soon."

## 10. Chalky, the family assistant (Plus)

Chalky is included in the paid ChalkBoard Plus plan. On Free you will see
a locked screen. **[Coming soon]** Upgrading from the app is not working yet.

With Plus:


Open with the **C** button or from the Family tab (**Ask Chalky**). Type a
question about meals, tasks, or the calendar and Chalky answers using your
household context. Chalky is an AI assistant: check important details such
as allergens and dates yourself. Chalky needs internet.

## 11. Settings (gear icon)

- **Chalky tips:** show or hide the tip card on Home.
- Family members and roles; invite management.
- Household **allergen / dietary** list (drives recipe filters and warnings;
  syncs across devices).
- Your plan (Free). **[Coming soon]** Upgrading to ChalkBoard Plus from the
  app is not working yet.
- Privacy options.

## 12. Your plan

You are on the **Free** plan. It includes everything in this guide except:

- Chalky, the assistant (section 10)
- Importing recipes from sites with no readable recipe data
- The Community recipe catalog

These are part of the paid ChalkBoard Plus plan (**[Coming soon]** in the app).

## 13. Offline, sync, and your data

- Edits save locally first and sync automatically when connected.
- If two devices edit the same item, the most recent edit wins (whole-row
  last-write-wins).
- Needs internet: sign-in, URL import, receipt scan,
  Google Calendar.
- Data is isolated per household in the database. Passwords are hashed.
  Backups run nightly off the server.

## 14. Troubleshooting

| Symptom | Try |
|---------|-----|
| "Could not reach server. Try again." | Check connection; the app keeps working offline and will sync later. |
| Receipt scan finds nothing | Retake in good light, flat receipt. |
| Community says "requires ChalkBoard Plus" | Expected on the Free plan. |
| New starter recipes missing | Seeding runs once per install; use Import to add more. |
| Google Calendar not syncing | Reconnect under Calendar > Connect Google Calendar. |
| Timer did not fire | Allow notifications for the app; timers stop if the app is closed. |

## 15. Not ready yet

- Health **Goals** tab.
- Upgrading to ChalkBoard Plus from the app.
- iPhone version.
- Timer alerts on other family phones.
- Attaching documents to appointments.
