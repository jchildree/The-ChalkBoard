# Plan 01: Harden and commit current branch

**Wave:** 1 (parallel with Plan 02)
**Consumes:** shipped recipes/randomizer/vacation code on
`feat/recipes-randomizer-vacation`.
**Produces:** unit-test coverage for recipe randomizer + vacation project type;
committed `scripts/harness/**` and `.claude/skills/**`; GIF artifacts gitignored;
green Android test suite.
**Owns exclusively:** `android/app/src/test/**`, `.gitignore`,
`scripts/harness/**`, `.claude/skills/**`.

## Collision rule

Before editing any file, run `git status <path>` and `git log -1 <path>` to
confirm no other plan's agent has an in-flight change. On collision, stop and
report.

## Goal

Bring the in-flight branch to a mergeable, tested state and stop tracking build
noise. No feature behavior changes.

## Architecture / tech stack

Kotlin + JUnit + Compose. Existing test lives at
`android/app/src/test/java/org/greensidegaming/chalkboard/data/cookbook/RecipeRandomizerTest.kt`.
Mirror its style for new tests. Repo hygiene via `.gitignore`.

## Steps

- [ ] Read `RecipeRandomizerTest.kt` and the randomizer source under
  `android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/` to confirm the
  public API under test.
- [ ] Add edge-case tests to `RecipeRandomizerTest.kt`: empty recipe list,
  single recipe, all-recipes-filtered-out (allergen/pantry), pinned-winner
  becomes tonight's dinner.
- [ ] Add `ProjectVacationTest.kt` under
  `android/app/src/test/java/org/greensidegaming/chalkboard/data/projects/` covering the
  vacation `ProjectType` mapping and any date-range logic.
- [ ] Append to `.gitignore`: `*.gif`, `.idea/caches/`. Remove the loose GIFs
  from the working tree (`git rm --cached` if already tracked; they are
  currently untracked so `.gitignore` suffices).
- [ ] Stage and commit `scripts/harness/**` and `.claude/skills/**` as their own
  commits (`chore(scripts): add android build harness`,
  `chore(skills): add parallel-wave-planning + stitch skills`).
- [ ] Verify: `cd android && ./gradlew :app:testDebugUnitTest` is green.

## Verify

```bash
cd android && ./gradlew :app:testDebugUnitTest
git status --porcelain   # GIFs no longer listed as untracked
```

## Self-review

- All new tests assert behavior, not implementation.
- No feature source modified (test + config only).
- GIFs ignored, not deleted from disk.
- Test suite green before handing off.
