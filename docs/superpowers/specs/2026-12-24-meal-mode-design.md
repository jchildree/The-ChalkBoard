# Meal Mode design

Status: approved 2026-12-24. Mockup: `docs/prototypes/meal-mode.html`, Kitchen coach.

## Tournament result (2026-12-24)

Kitchen coach beat Folder tabs in the final. Borrowed from Ticket rail: a per-recipe check-off list of steps below the coach.

## Requirements

- Platforms: Android and the iPhone web app. iOS waits.
- Works on a phone and on a tablet.
- Ways in: "Cook this too" on a recipe, pick several at once, load today's meal plan.
- Main view: the single next thing to do, then "Meanwhile" for the other dishes, then step checklists.
- Each recipe keeps its own place.
- All running timers are visible and labelled by dish.
- Finishing together: suggest when to start each dish.
- Leaving keeps the session, with a "Back to cooking" banner until it is ended.

## Step times

- Use what recipes already have. A step with a timer uses that time; the rest of the recipe total is split across the other steps. No recipe edits, no AI estimate.
