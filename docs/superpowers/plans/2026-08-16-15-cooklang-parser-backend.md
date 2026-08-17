# Plan 15: Cooklang parser + cook_source storage + legacy backfill (backend)

**Wave:** 1 (runs alone; Plans 16 and 17 depend on it)
**Consumes:** `recipes.Recipe` struct + `recipe_row_version_seq` sync model
  (`backend/internal/recipes/store.go`); `recipes` table
  (`backend/db/migrations/0008_recipes.sql`, `0016_recipe_steps.sql`);
  `handleRecipesSync` (`backend/internal/httpapi/recipes_handlers.go`).
**Produces:**
  - `recipes.cook_source text` column (canonical Cooklang markup, authoritative).
  - Go `cooklang.Parse(src string) (ParsedRecipe, error)` wrapper over vendored
    `github.com/aquilax/cooklang-go`.
  - `ParsedRecipe` JSON shape returned on every recipe in the sync response:
    `parsed: { ingredients:[{name,quantity,unit}], cookware:[{name,quantity}],
    timers:[{name,seconds,raw}], steps:[string], metadata:{key:value},
    servings:int }`. `servings` from the `servings:` metadata key (0 if absent).
  - Legacy backfill: existing recipes with empty `cook_source` get one
    synthesized from `ingredients` + `steps` newline text (best-effort).
**Owns exclusively:**
  `backend/internal/recipes/**`,
  `backend/internal/httpapi/recipes_handlers.go`,
  `backend/db/migrations/0017_recipe_cook_source.sql`,
  `backend/go.mod`, `backend/go.sum`

## Goal

Recipes store ingredients/steps as flat newline text, so nothing downstream can
scale quantities or aggregate a shopping list. Introduce Cooklang as the
authoritative recipe source: add a `cook_source` text column holding canonical
`.cook` markup, parse it server-side with the vendored `cooklang-go` library,
and return a structured `ParsedRecipe` on every recipe in the sync response so
clients render structure without shipping their own parser. Backfill existing
recipes into `cook_source` best-effort so legacy data participates.

## Architecture / Tech Stack

Go (chi, pgx). Parser is backend-authoritative (decided): clients receive
pre-parsed JSON; offline client edits round-trip as raw `cook_source` and gain
structure on the next sync. Vendor `github.com/aquilax/cooklang-go` (MIT) rather
than hand-rolling the spec. Storage stays whole-row LWW on `updated_ts`;
`cook_source` is just another column in the existing select/upsert/sync paths.
Parsing happens on read (in `selectRecipesSince`) and is attached to the wire
struct as a computed `Parsed` field (never stored). Backfill runs as a one-shot
Go pass invoked from the sync path lazily OR as a SQL-then-Go migration; we use a
Go helper so the Cooklang synthesis logic lives with the parser.

## Tasks

### Task 1: Vendor cooklang-go

- [ ] `cd backend && go get github.com/aquilax/cooklang-go@latest`, then
      `go mod tidy`. Confirm it lands in `go.mod`/`go.sum`.
- [ ] Read the vendored package's exported API (in the module cache:
      `go doc github.com/aquilax/cooklang-go`). Confirm the real names for:
      recipe parse entrypoint, per-step ingredient/cookware/timer accessors,
      amount (quantity+unit) shape, and metadata map. The wrapper in Task 2 must
      match the ACTUAL vendored signatures, not the names guessed here.

### Task 2: Cooklang wrapper package

- [ ] Create `backend/internal/recipes/cooklang.go` with:
      ```go
      package recipes

      type ParsedIngredient struct {
          Name     string  `json:"name"`
          Quantity float64 `json:"quantity"` // 0 when unspecified
          Unit     string  `json:"unit"`
      }
      type ParsedCookware struct {
          Name     string  `json:"name"`
          Quantity float64 `json:"quantity"`
      }
      type ParsedTimer struct {
          Name    string  `json:"name"`
          Seconds float64 `json:"seconds"` // normalized from min/hr/sec
          Raw     string  `json:"raw"`
      }
      type ParsedRecipe struct {
          Ingredients []ParsedIngredient `json:"ingredients"`
          Cookware    []ParsedCookware   `json:"cookware"`
          Timers      []ParsedTimer      `json:"timers"`
          Steps       []string           `json:"steps"`
          Metadata    map[string]string  `json:"metadata"`
          Servings    int                `json:"servings"`
      }
      // Parse turns canonical Cooklang markup into a ParsedRecipe. On a parse
      // error it returns a zero ParsedRecipe with all slices non-nil and the
      // error; callers treat a parse failure as "no structure" (empty parsed)
      // rather than dropping the recipe.
      func Parse(src string) (ParsedRecipe, error)
      ```
- [ ] Implement `Parse` by delegating to the vendored parser and mapping its
      types into `ParsedRecipe`. Normalize timers to `Seconds` (min*60, hr*3600;
      keep `Raw`). Populate `Steps` as the plain-text of each step/direction.
      Read `Servings` from `Metadata["servings"]` (parse leading integer, 0 if
      absent/unparseable). Always initialize slices to non-nil and `Metadata` to
      a non-nil map so JSON emits `[]`/`{}` not `null`.
- [ ] Add `backend/internal/recipes/cooklang_test.go`: parse a sample with
      `@egg{2}`, `@flour{200%g}`, `#bowl`, `~{10%min}`, and `servings: 4`
      metadata; assert ingredient qty/unit, cookware, timer seconds=600,
      servings=4. Add a malformed-input case asserting non-nil empty slices + err.

### Task 3: Legacy synthesis helper

- [ ] In `cooklang.go`, add
      `func SynthesizeCookSource(ingredients, steps string) string`: build
      canonical markup from newline text. Each ingredient line becomes
      `@line{}` if it has no digits, or a best-effort `@name{qty%unit}` when a
      leading `qty unit rest` pattern is detected (regex
      `^\s*([\d./]+)\s*(\w+)?\s+(.*)$`). Each step line is emitted verbatim as a
      step paragraph. This is intentionally lossy.
      ```go
      // ponytail: heuristic backfill, not a real NLP ingredient parser.
      // Recipes needing precise structure get re-entered as Cooklang by hand.
      ```
- [ ] Test `SynthesizeCookSource` round-trips through `Parse`: input
      `"2 cup flour\nsalt"` yields an ingredient `flour` qty 2 unit `cup` and an
      unquantified `salt`.

### Task 4: Add cook_source column + backfill migration

- [ ] Create `backend/db/migrations/0017_recipe_cook_source.sql`:
      ```sql
      ALTER TABLE recipes ADD COLUMN cook_source text NOT NULL DEFAULT '';
      ```
      (Leave backfill to the Go pass in Task 5 so synthesis logic is shared;
      note this in a SQL comment.)

### Task 5: Wire cook_source through store + parse on read

- [ ] In `store.go`: add `CookSource string \`json:"cook_source"\`` to `Recipe`
      and a computed `Parsed *ParsedRecipe \`json:"parsed,omitempty"\`` field
      (never scanned/inserted).
- [ ] Add `cook_source` to `recipeCols`, `upsertRecipe` (new column + EXCLUDED),
      `scanRecipe`, and `applyRecipeMutations`' `tx.Exec` args. Keep column order
      consistent across all four.
- [ ] On mutation apply: if incoming `m.CookSource == ""` but
      (`m.Ingredients != ""` or `m.Steps != ""`), set
      `m.CookSource = SynthesizeCookSource(m.Ingredients, m.Steps)` before
      upsert. This backfills legacy rows the first time they sync through.
- [ ] In `selectRecipesSince`, after scanning each row set
      `p, _ := Parse(rc.CookSource); rc.Parsed = &p`. Parse errors leave an
      empty parsed struct (non-nil), never fail the sync.
- [ ] Add a one-time server-start backfill for rows already stored:
      `func (s *Store) BackfillCookSource(ctx context.Context) error` that
      updates every recipe where `cook_source = ''` and
      (`ingredients <> ''` or `steps <> ''`) using `SynthesizeCookSource`.
      Iterate per household is unnecessary (backfill is content-only); run it as
      a superuser UPDATE guarded to `cook_source = ''`. Call it once from
      wherever migrations/boot happen (see `backend/cmd` main); if boot wiring is
      out of scope, expose it and note it must be invoked once.

### Task 6: Backend tests

- [ ] Extend `backend/internal/httpapi/recipes_sync_integration_test.go`:
      push a mutation with `cook_source: "@flour{200%g}\n\nMix."`, pull it back,
      assert `parsed.ingredients[0].name == "flour"`, qty 200, unit `g`, and
      `parsed.steps` non-empty.
- [ ] Add a test that a legacy mutation (empty `cook_source`, non-empty
      `ingredients`) comes back with a synthesized `cook_source` and non-empty
      `parsed.ingredients`.

## Verify

- Backend docker one-liner from `CLAUDE.md` on `golang:1.24-alpine`:
  `go mod tidy && go vet ./... && go build ./... && go test ./...`, all green.
- Confirm `parsed` appears in the sync JSON (not `null`) for a recipe with
  `cook_source`.
- Confirm a malformed `cook_source` returns empty parsed arrays, not a 500.

## Self-Review

- One backend vertical: dependency -> wrapper -> column -> parse-on-read ->
  backfill -> tests. ~7 files, 1 migration, 1 new dep. Top of the files band but
  single-domain; splitting parser from storage would create a same-wave collision
  on `store.go`.
- Parser authoritative server-side per the decided architecture; offline client
  edits show raw until next sync. Documented as the C-plan seam limitation.
- Backfill is deliberately lossy (`ponytail:` comment); precise recipes are
  re-authored as Cooklang, not machine-recovered.
