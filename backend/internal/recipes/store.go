package recipes

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

// Recipe is the wire and storage shape of a recipe. RowVersion is
// server-assigned (clients send 0); UpdatedTs is the client wall-clock stamp
// that drives whole-row last-write-wins. Ingredients and Allergens are
// newline-joined text (the client joins/splits).
type Recipe struct {
	ID          string `json:"id"`
	Title       string `json:"title"`
	Description string `json:"description"`
	Minutes     int    `json:"minutes"`
	Cuisine     string `json:"cuisine"`
	Protein     string `json:"protein"`
	Ingredients string `json:"ingredients"`
	Steps       string `json:"steps"`
	Allergens   string `json:"allergens"`
	UpdatedTs   int64  `json:"updated_ts"`
	Deleted     bool   `json:"deleted"`
	RowVersion  int64  `json:"row_version"`
}

const recipeCols = `id, title, description, minutes, cuisine, protein, ingredients, steps, allergens, updated_ts, deleted, row_version`

const selectRecipeForUpdate = `
SELECT ` + recipeCols + `
FROM recipes WHERE id = $1 FOR UPDATE`

const upsertRecipe = `
INSERT INTO recipes (id, household_id, title, description, minutes, cuisine, protein, ingredients, steps, allergens, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, nextval('recipe_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    title = EXCLUDED.title,
    description = EXCLUDED.description,
    minutes = EXCLUDED.minutes,
    cuisine = EXCLUDED.cuisine,
    protein = EXCLUDED.protein,
    ingredients = EXCLUDED.ingredients,
    steps = EXCLUDED.steps,
    allergens = EXCLUDED.allergens,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version`

const selectRecipesSinceSQL = `
SELECT ` + recipeCols + `
FROM recipes WHERE row_version > $1 ORDER BY row_version`

// RecipeSyncResult carries every recipe returned by one sync round-trip. Cursor
// is the max row_version (or since if nothing changed) so an idempotent replay
// leaves the cursor unmoved.
type RecipeSyncResult struct {
	Cursor  int64
	Recipes []Recipe
}

// SyncRecipes applies mutations under the caller's household in ONE tx
// (whole-row LWW: an incoming row wins only when its updated_ts is strictly
// newer than the locked stored row's; new rows always apply), then returns
// every recipe with row_version > since.
func (s *Store) SyncRecipes(ctx context.Context, householdID string, since int64, muts []Recipe) (RecipeSyncResult, error) {
	res := RecipeSyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyRecipeMutations(ctx, tx, householdID, muts); err != nil {
			return err
		}

		out, maxVer, err := selectRecipesSince(ctx, tx, since)
		if err != nil {
			return err
		}

		res.Recipes = out
		if maxVer > res.Cursor {
			res.Cursor = maxVer
		}
		return nil
	})
	if err != nil {
		return RecipeSyncResult{Cursor: since}, err
	}

	return res, nil
}

func applyRecipeMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []Recipe) error {
	for _, m := range muts {
		stored, found, err := lockRecipe(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertRecipe,
			m.ID, householdID, m.Title, m.Description, m.Minutes, m.Cuisine,
			m.Protein, m.Ingredients, m.Steps, m.Allergens, m.UpdatedTs, m.Deleted,
		); err != nil {
			return err
		}
	}
	return nil
}

func lockRecipe(ctx context.Context, tx pgx.Tx, id string) (Recipe, bool, error) {
	rc, err := scanRecipe(tx.QueryRow(ctx, selectRecipeForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Recipe{}, false, nil
	}
	if err != nil {
		return Recipe{}, false, err
	}
	return rc, true, nil
}

func selectRecipesSince(ctx context.Context, tx pgx.Tx, since int64) ([]Recipe, int64, error) {
	rows, err := tx.Query(ctx, selectRecipesSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Recipe
	var maxVer int64
	for rows.Next() {
		rc, err := scanRecipe(rows)
		if err != nil {
			return nil, 0, err
		}
		out = append(out, rc)
		if rc.RowVersion > maxVer {
			maxVer = rc.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}

type scanner interface {
	Scan(dest ...any) error
}

func scanRecipe(row scanner) (Recipe, error) {
	var rc Recipe
	err := row.Scan(
		&rc.ID, &rc.Title, &rc.Description, &rc.Minutes, &rc.Cuisine,
		&rc.Protein, &rc.Ingredients, &rc.Steps, &rc.Allergens, &rc.UpdatedTs,
		&rc.Deleted, &rc.RowVersion,
	)
	return rc, err
}
