# Plan 16: Shopping-list aggregation + aisle config (backend)

**Wave:** 2 (parallel with Plan 17; both depend on Plan 15)
**Consumes:** `recipes.ParsedRecipe` + `recipes.Parse(src)` (Plan 15,
  `backend/internal/recipes/cooklang.go`); `recipes.Store` + `recipes` table
  with `cook_source` (Plan 15); `db.WithHousehold` RLS wrapper; route
  registration in `backend/internal/httpapi/server.go`.
**Produces:**
  - `POST /v1/shopping/aggregate` -- body
    `{ recipe_ids:[uuid], inline:[{cook_source,scale}], scale:float }` ->
    `{ aisles:[{ name, items:[{name,quantity,unit}] }], ungrouped:[...] }`.
    Combines parsed ingredients across the given recipes, multiplies each by its
    scale, sums like `(name,unit)` pairs, groups by the household aisle map.
  - `GET /v1/shopping/aisles` -> `{ conf:string }` and
    `PUT /v1/shopping/aisles` (body `{ conf:string }`) -- per-household
    `aisle.conf` text (Cooklang aisle format: `[Category]` headers, one
    ingredient synonym per line).
  - `household_aisles(household_id, conf)` table + default seed.
**Owns exclusively:**
  `backend/internal/shopping/**`,
  `backend/internal/httpapi/shopping_handlers.go`,
  `backend/db/migrations/0018_household_aisles.sql`

> Shared file note: this plan registers two routes in `server.go`, which Plan 15
> does not touch. If any wave-2 sibling also edited `server.go` there would be a
> collision -- Plan 17 is Android-only, so `server.go` is exclusively this plan's
> within the wave. Still run the collision check before editing it.

## Cooklang syntax note (from Plan 15 execution)

Sample `.cook` sources in tests must use canonical form: `>> servings: N` for
metadata (NOT YAML front-matter), and `{}` on bare cookware/ingredients
(`#bowl{}`, `@salt{}`) so trailing punctuation is not absorbed into the name.
Aggregation delegates to `recipes.Parse` (`cooklang.ParseString` under the hood).

## Goal

Give a household one call that turns "these recipes at these servings" into a
de-duplicated, aisle-grouped shopping list. Ingredient structure comes from
Plan 15's parser; this plan adds the aggregation math, the per-household aisle
categorization (Cooklang `aisle.conf`), and the endpoints the Android shopping
screen (Plan 18) calls.

## Architecture / Tech Stack

Go (chi, pgx). New `internal/shopping` package holds pure aggregation logic
(testable without a DB) plus a small store for the aisle config. Aisle config is
one text blob per household in canonical Cooklang aisle format, parsed into a
`map[ingredientName]category`. Aggregation is: parse each source's `cook_source`
(reuse `recipes.Parse`), scale quantities, sum by `(lowercased name, unit)`,
then bucket by aisle (default bucket `"Other"` / `ungrouped` when unknown).
Endpoints are household-scoped through `db.WithHousehold` exactly like recipes.

## Tasks

### Task 1: Aisle config storage + migration

- [ ] `backend/db/migrations/0018_household_aisles.sql`:
      ```sql
      CREATE TABLE household_aisles (
          household_id uuid PRIMARY KEY REFERENCES households (id) ON DELETE CASCADE,
          conf         text NOT NULL DEFAULT ''
      );
      ALTER TABLE household_aisles ENABLE ROW LEVEL SECURITY;
      ALTER TABLE household_aisles FORCE  ROW LEVEL SECURITY;
      CREATE POLICY household_aisles_isolation ON household_aisles
          USING (household_id = current_setting('app.household_id')::uuid)
          WITH CHECK (household_id = current_setting('app.household_id')::uuid);
      GRANT SELECT, INSERT, UPDATE, DELETE ON household_aisles TO chalkboard_app;
      ```
- [ ] Add a Go default aisle conf constant (`shopping.DefaultAisleConf`) with
      common categories (Produce, Dairy, Meat, Bakery, Pantry, Frozen, Other)
      and a handful of seed ingredients each. `GET` returns this when a
      household has no stored row yet.

### Task 2: Aisle conf parser

- [ ] `backend/internal/shopping/aisle.go`:
      `func ParseAisleConf(conf string) map[string]string` -- lines under a
      `[Category]` header map each ingredient synonym (lowercased, trimmed) to
      that category. Blank lines and `#` comments ignored. Returns
      name -> category.
- [ ] `func CategoryFor(name string, aisles map[string]string) string` --
      lowercased exact match, else `"Other"`.
- [ ] Test both against a small conf with two categories.

### Task 3: Aggregation logic

- [ ] `backend/internal/shopping/aggregate.go`:
      ```go
      type Source struct {
          CookSource string
          Scale      float64 // <=0 treated as 1
      }
      type LineItem struct {
          Name     string  `json:"name"`
          Quantity float64 `json:"quantity"`
          Unit     string  `json:"unit"`
      }
      type Aisle struct {
          Name  string     `json:"name"`
          Items []LineItem `json:"items"`
      }
      type Result struct {
          Aisles    []Aisle    `json:"aisles"`
          Ungrouped []LineItem `json:"ungrouped"`
      }
      func Aggregate(sources []Source, globalScale float64, aisles map[string]string) Result
      ```
- [ ] Implementation: for each source, `recipes.Parse(cook_source)`, multiply
      each ingredient quantity by `source.Scale * globalScale` (each defaulting
      to 1 when <=0). Sum into a map keyed by `(lowercased name, unit)`; an
      unquantified ingredient (qty 0) stays qty 0 and is listed once. Bucket each
      summed item by `CategoryFor`. `"Other"` items go to `Ungrouped`; the rest
      to `Aisles` sorted by category name, items sorted by name. Deterministic
      ordering (no map iteration in output).
- [ ] Test: two recipes sharing `flour` in different units stay separate; same
      unit sums; scale doubles quantities; unknown ingredient lands in
      `Ungrouped`.

### Task 4: Aisle store

- [ ] `backend/internal/shopping/store.go`: `Store` over `*pgxpool.Pool` with
      `GetAisleConf(ctx, householdID) (string, error)` (returns
      `DefaultAisleConf` when no row) and
      `SetAisleConf(ctx, householdID, conf) error` (upsert), both wrapped in
      `db.WithHousehold`. Add `NewStore(pool)`.

### Task 5: Handlers + routes

- [ ] `backend/internal/httpapi/shopping_handlers.go`:
      `handleShoppingAggregate`, `handleGetAisles`, `handlePutAisles`. All read
      the principal (`PrincipalFrom`), 401 if absent, mirroring
      `recipes_handlers.go`. Aggregate: load recipes named by `recipe_ids` via
      the recipes store (their `cook_source`), append `inline` sources, call
      `shopping.Aggregate` with the household's parsed aisle map, return the
      result.
- [ ] Add a `shopping.Store` (and reuse the existing `recipes.Store`) to the
      `Server` struct + constructor; register the three routes in `server.go`
      next to the recipes route. Run the collision check on `server.go` first.

### Task 6: Integration test

- [ ] `backend/internal/httpapi/shopping_integration_test.go`: seed two recipes
      with overlapping ingredients, `POST /v1/shopping/aggregate` with both ids
      and `scale: 2`, assert summed + scaled quantities and aisle grouping.
      `PUT` then `GET` `/v1/shopping/aisles` round-trips a custom conf.

## Verify

- Backend docker one-liner (`golang:1.24-alpine`):
  `go mod tidy && go vet ./... && go build ./... && go test ./...`, green.
- Manually `POST /v1/shopping/aggregate` with two known recipe ids; confirm
  aisle-grouped, de-duplicated, scaled output and no `null` arrays.

## Self-Review

- One backend vertical: config storage -> conf parser -> aggregation ->
  store -> endpoints -> test. ~6 files, 1 migration, 3 new routes (top of the
  surfaces band; the three routes are one cohesive shopping surface).
- Aggregation is pure and DB-free (fast unit tests); only the store + handlers
  touch pgx.
- Consumes only Plan 15's `Parse`/`ParsedRecipe`; produces endpoints Plan 18
  consumes. No Android files touched -> disjoint from Plan 17 in the same wave.
