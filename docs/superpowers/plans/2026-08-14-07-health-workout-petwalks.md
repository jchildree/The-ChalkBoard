# Plan 07: Health workout generator and pet walk streaks

**Wave:** 3 (parallel with Plans 04, 05, 06)
**Consumes:** `WithHousehold(ctx)` RLS guard (Plan 02); existing health/steps
sync and data layer.
**Produces:** equipment-preset workout generator with per-exercise swap;
pet-walk streak tracker with route selector and streak count.
**Owns exclusively:**
`android/app/src/main/java/org/greensidegaming/chalkboard/ui/health/**`,
`android/app/src/main/java/org/greensidegaming/chalkboard/data/health/**`,
`backend/internal/httpapi/health_handler.go`,
`backend/db/migrations/00NN_health.sql`.

## Re-scope (2026-08-14, verified against code): CLIENT DONE, BACKEND GAP

Already built: `data/health/WorkoutGenerator.kt` (equipment presets + swap) and
`data/health/WalkStreak.kt` (streak tracker), both unit-tested
(`WorkoutGeneratorTest.kt`, `WalkStreakTest.kt`); `ui/health` screens.
Backend has only `/v1/health/steps`.

Remaining gap: server-side persistence + sync for workouts and pet walks
(`pet_walk`, `workout_log` tables + sync payload). Scope narrows to the backend
slice; the Android generator/streak logic is shipped and tested. If pet
walks/workouts stay device-local by design, this plan drops to zero -- confirm
the sync requirement before executing.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>`. On
collision, stop and report.

## Goal

Generate a daily workout from an equipment preset (none/dumbbells/full gym) with
live exercise swaps, and track pet-walk streaks with a route selector.

## Architecture / tech stack

Workout generation is a client-side deterministic pick from a seeded exercise
catalog keyed by equipment; nothing LLM-bound. Pet walks and streaks persist per
household and sync via the existing health path.

## Steps

- [ ] Migration `00NN_health.sql`: `pet_walk` (household_id, pet, route, date,
  distance) and `workout_log` (household_id, date, preset, exercises_json). RLS
  per Plan 02.
- [ ] `health_handler.go`: extend health sync to carry pet walks + workout logs
  via `WithHousehold`. Wire routes.
- [ ] Android `data/health/`: exercise catalog keyed by equipment; generator
  (pure function) + swap logic; pet-walk + streak repository.
- [ ] Android `ui/health/`: workout card with preset selector and per-exercise
  swap; pet-walk section with route selector and streak badge.
- [ ] Tests: Android unit tests for generator determinism, swap keeps equipment
  constraint, streak increments/breaks correctly.

## Verify

```bash
docker run --rm -v "$PWD/backend":/src -w /src golang:1.24-alpine \
  sh -c "go vet ./... && go build ./... && go test ./..."
cd android && ./gradlew :app:testDebugUnitTest
```

## Self-review

- Generator + swap + streak are pure, unit-tested functions.
- Swap never returns an exercise outside the selected equipment set.
- Streak logic handles missed-day breaks and same-day dedupe.
- Handler wraps `WithHousehold`.
