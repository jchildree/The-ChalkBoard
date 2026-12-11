package recipes

import (
	"context"
	"errors"
	"log"
	"strings"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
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
	CookSource  string `json:"cook_source"`
	UpdatedTs   int64  `json:"updated_ts"`
	Deleted     bool   `json:"deleted"`
	RowVersion  int64  `json:"row_version"`
	IsCommunity bool   `json:"isCommunity"`
	ImageURL    string `json:"image_url"`

	// Parsed is computed from CookSource on read and never scanned or stored.
	Parsed *ParsedRecipe `json:"parsed,omitempty"`
}

const recipeCols = `id, title, description, minutes, cuisine, protein, ingredients, steps, allergens, cook_source, updated_ts, deleted, row_version, is_community, image_url`

const selectRecipeForUpdate = `
SELECT ` + recipeCols + `
FROM recipes WHERE id = $1 FOR UPDATE`

const upsertRecipe = `
INSERT INTO recipes (id, household_id, title, description, minutes, cuisine, protein, ingredients, steps, allergens, cook_source, updated_ts, deleted, row_version, image_url)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, nextval('recipe_row_version_seq'), $14)
ON CONFLICT (id) DO UPDATE SET
    title = EXCLUDED.title,
    description = EXCLUDED.description,
    minutes = EXCLUDED.minutes,
    cuisine = EXCLUDED.cuisine,
    protein = EXCLUDED.protein,
    ingredients = EXCLUDED.ingredients,
    steps = EXCLUDED.steps,
    allergens = EXCLUDED.allergens,
    cook_source = EXCLUDED.cook_source,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    image_url = EXCLUDED.image_url,
    row_version = EXCLUDED.row_version`

const selectRecipesSinceSQL = `
SELECT ` + recipeCols + `
FROM recipes WHERE row_version > $1 AND is_library = false ORDER BY row_version`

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

// One row the server cannot store must not fail the batch, or the phone resends
// it forever and nothing else ever syncs.
func applyRecipeMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []Recipe) error {
	for _, m := range muts {
		// The app's built-in samples have ids like "seed-avocado-toast".
		if uuid.Validate(m.ID) != nil {
			continue
		}
		// A nested Begin is a savepoint, so a refused row rolls back alone.
		err := pgx.BeginFunc(ctx, tx, func(row pgx.Tx) error {
			return applyRecipeMutation(ctx, row, householdID, m)
		})
		var pgErr *pgconn.PgError
		if errors.As(err, &pgErr) && pgErr.Code == "42501" {
			// Row level security: a library or another household's recipe.
			log.Printf("recipes sync: skipped %s, not writable by this household", m.ID)
			continue
		}
		if err != nil {
			return err
		}
	}
	return nil
}

func applyRecipeMutation(ctx context.Context, tx pgx.Tx, householdID string, m Recipe) error {
	stored, found, err := lockRecipe(ctx, tx, m.ID)
	if err != nil {
		return err
	}
	if found && m.UpdatedTs <= stored.UpdatedTs {
		return nil
	}
	m.ImageURL = cleanImageURL(m.ImageURL, stored.ImageURL)
	reconcileSource(&m, stored)
	fillTags(&m)
	_, err = tx.Exec(ctx, upsertRecipe,
		m.ID, householdID, m.Title, m.Description, m.Minutes, m.Cuisine,
		m.Protein, m.Ingredients, m.Steps, m.Allergens, m.CookSource, m.UpdatedTs, m.Deleted, m.ImageURL,
	)
	return err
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
		forClient(&rc)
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
		&rc.Protein, &rc.Ingredients, &rc.Steps, &rc.Allergens, &rc.CookSource,
		&rc.UpdatedTs, &rc.Deleted, &rc.RowVersion, &rc.IsCommunity, &rc.ImageURL,
	)
	return rc, err
}

const listHouseholdRecipesSQL = `
SELECT ` + recipeCols + `
FROM recipes WHERE deleted = false AND household_id = current_setting('app.household_id')::uuid ORDER BY row_version`

// ListHousehold returns all non-deleted recipes for the household.
func (s *Store) ListHousehold(ctx context.Context, householdID string) ([]Recipe, error) {
	var out []Recipe
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		rows, err := tx.Query(ctx, listHouseholdRecipesSQL)
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			rc, err := scanRecipe(rows)
			if err != nil {
				return err
			}
			out = append(out, rc)
		}
		return rows.Err()
	})
	return out, err
}

const selectCommunityRecipeSQL = `
SELECT ` + recipeCols + `
FROM recipes WHERE id = $1 AND deleted = false`

// GetCommunity fetches a single community recipe by ID.
// Runs under WithHousehold so the RLS permissive clause for is_community applies.
func (s *Store) GetCommunity(ctx context.Context, householdID, id string) (Recipe, bool, error) {
	var rc Recipe
	var found bool
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		r, err := scanRecipe(tx.QueryRow(ctx, selectCommunityRecipeSQL, id))
		if errors.Is(err, pgx.ErrNoRows) {
			return nil
		}
		if err != nil {
			return err
		}
		rc = r
		found = true
		return nil
	})
	return rc, found, err
}

const cloneRecipeSQL = `
INSERT INTO recipes (id, household_id, title, description, minutes, cuisine, protein, ingredients, steps, allergens, cook_source, updated_ts, deleted, row_version, image_url)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, false, nextval('recipe_row_version_seq'), $13)
RETURNING ` + recipeCols

// CloneRecipe inserts src as a new household-owned recipe and returns the stored row.
func (s *Store) CloneRecipe(ctx context.Context, householdID string, src Recipe, newID string, nowTs int64) (Recipe, error) {
	var out Recipe
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		row := tx.QueryRow(ctx, cloneRecipeSQL,
			newID, householdID, src.Title, src.Description, src.Minutes,
			src.Cuisine, src.Protein, src.Ingredients, src.Steps, src.Allergens,
			src.CookSource, nowTs, src.ImageURL,
		)
		rc, err := scanRecipe(row)
		if err != nil {
			return err
		}
		out = rc
		return nil
	})
	return out, err
}

const listCommunitySQL = `
SELECT ` + recipeCols + `
FROM recipes
WHERE is_community = true AND community_hidden = false AND deleted = false
  AND ($1::text = '' OR title ILIKE '%' || $1 || '%')
  AND ($2::text = '' OR cuisine ILIKE $2)
  AND ($3::text = '' OR protein ILIKE $3)
  AND ($4::text = '' OR NOT (
      regexp_replace(lower(title || ' ' || cook_source || ' ' || ingredients || ' ' || allergens), $7::text, ' ', 'g') ~ $8::text
  ))
  AND ($5::text = '' OR (updated_ts, id) < (
      (SELECT updated_ts FROM recipes WHERE id = NULLIF($5::text, '')::uuid),
      NULLIF($5::text, '')::uuid
  ))
ORDER BY updated_ts DESC, id DESC
LIMIT $6`

// ListCommunity returns community recipes matching the given filters, ordered
// newest-first. cursor is the id of the last-seen recipe; pass "" for the
// first page. Returns the id of the last recipe in the result as nextCursor,
// or "" when there are no more pages.
// Runs under WithHousehold so the RLS permissive clause for is_community applies.
func (s *Store) ListCommunity(ctx context.Context, householdID, search, cuisine, protein, dietary, cursor string, limit int) ([]Recipe, string, error) {
	if limit <= 0 || limit > 50 {
		limit = 20
	}
	// An unknown dietary name filters nothing, so the empty string stands in for it.
	dietSafe, dietExcl, known := dietFilter(dietary)
	if !known {
		dietary = ""
	}
	var out []Recipe
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		// fetch limit+1 to detect whether another page exists
		rows, err := tx.Query(ctx, listCommunitySQL, search, cuisine, protein, dietary, cursor, limit+1, dietSafe, dietExcl)
		if err != nil {
			return err
		}
		defer rows.Close()

		for rows.Next() {
			rc, err := scanRecipe(rows)
			if err != nil {
				return err
			}
			out = append(out, rc)
		}
		return rows.Err()
	})
	if err != nil {
		return nil, "", err
	}

	var nextCursor string
	if len(out) > limit {
		nextCursor = out[limit-1].ID
		out = out[:limit]
	}
	return out, nextCursor, nil
}

const selectOwnedRecipeSQL = `
SELECT ` + recipeCols + `
FROM recipes WHERE id = $1 AND deleted = false FOR UPDATE`

const publishCommunitySQL = `
UPDATE recipes SET is_community = true WHERE id = $1`

const identicalBuiltinSQL = `
SELECT 1 FROM recipes
WHERE household_id IS NULL AND is_community = true AND deleted = false
  AND title = $1 AND description = $2 AND minutes = $3 AND cuisine = $4
  AND protein = $5 AND ingredients = $6 AND steps = $7 AND allergens = $8
  AND cook_source = $9 AND image_url = $10
LIMIT 1`

// ErrUnchangedBuiltin means the recipe is still identical to a built-in one.
var ErrUnchangedBuiltin = errors.New("recipe is unchanged from a built-in recipe")

// PublishCommunity marks a household-owned recipe as a community recipe.
// Returns an error when the recipe is not found, not owned by the household,
// already community, or has no ingredients.
func (s *Store) PublishCommunity(ctx context.Context, householdID, recipeID string) (Recipe, error) {
	var out Recipe
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		rc, err := scanRecipe(tx.QueryRow(ctx, selectOwnedRecipeSQL, recipeID))
		if errors.Is(err, pgx.ErrNoRows) {
			return errors.New("not found")
		}
		if err != nil {
			return err
		}
		if rc.IsCommunity {
			return errors.New("already community")
		}
		if rc.Ingredients == "" && rc.CookSource == "" {
			return errors.New("recipe must have at least one ingredient")
		}
		if rc.Title == "" {
			return errors.New("recipe must have a title")
		}
		var one int
		err = tx.QueryRow(ctx, identicalBuiltinSQL, rc.Title, rc.Description, rc.Minutes,
			rc.Cuisine, rc.Protein, rc.Ingredients, rc.Steps, rc.Allergens,
			rc.CookSource, rc.ImageURL).Scan(&one)
		if err == nil {
			return ErrUnchangedBuiltin
		}
		if !errors.Is(err, pgx.ErrNoRows) {
			return err
		}
		if _, err := tx.Exec(ctx, publishCommunitySQL, recipeID); err != nil {
			return err
		}
		rc.IsCommunity = true
		out = rc
		return nil
	})
	return out, err
}

const insertFlagSQL = `
INSERT INTO community_flags (recipe_id, household_id)
VALUES ($1, $2)
ON CONFLICT (recipe_id, household_id) DO NOTHING`

const incrementFlagSQL = `
UPDATE recipes SET flag_count = flag_count + 1 WHERE id = $1 RETURNING flag_count`

const hideCommunitySQL = `
UPDATE recipes SET community_hidden = true WHERE id = $1`

// FlagCommunity records a flag against a community recipe.
// Idempotent per household. Returns true when the recipe crossed the
// threshold of 10 flags and was globally hidden.
func (s *Store) FlagCommunity(ctx context.Context, householdID, recipeID string) (bool, error) {
	var hiddenGlobally bool
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		tag, err := tx.Exec(ctx, insertFlagSQL, recipeID, householdID)
		if err != nil {
			return err
		}
		if tag.RowsAffected() == 0 {
			// already flagged by this household; idempotent
			return nil
		}
		var flagCount int
		if err := tx.QueryRow(ctx, incrementFlagSQL, recipeID).Scan(&flagCount); err != nil {
			return err
		}
		if flagCount >= 10 {
			if _, err := tx.Exec(ctx, hideCommunitySQL, recipeID); err != nil {
				return err
			}
			hiddenGlobally = true
		}
		return nil
	})
	return hiddenGlobally, err
}

// BackfillCookSource synthesizes cook_source for every already-stored recipe
// that has none but does carry legacy ingredients/steps text. It connects with
// the owner/superuser role (which is RLS-exempt) because the pass spans all
// households at once; the app pool sets app.household_id per request and could
// not see cross-household rows. Only rows with an empty cook_source are
// touched, so it is idempotent.
// Invoke once at boot after migrations.
func BackfillCookSource(ctx context.Context, databaseURL string) error {
	conn, err := pgx.Connect(ctx, databaseURL)
	if err != nil {
		return err
	}
	defer conn.Close(ctx)

	const q = `SELECT id, ingredients, steps FROM recipes
WHERE cook_source = '' AND (ingredients <> '' OR steps <> '')`
	rows, err := conn.Query(ctx, q)
	if err != nil {
		return err
	}
	type row struct {
		id          string
		ingredients string
		steps       string
	}
	var pending []row
	for rows.Next() {
		var r row
		if err := rows.Scan(&r.id, &r.ingredients, &r.steps); err != nil {
			rows.Close()
			return err
		}
		pending = append(pending, r)
	}
	rows.Close()
	if err := rows.Err(); err != nil {
		return err
	}

	for _, r := range pending {
		src := SynthesizeCookSource(r.ingredients, r.steps)
		if _, err := conn.Exec(ctx,
			`UPDATE recipes SET cook_source = $2 WHERE id = $1 AND cook_source = ''`,
			r.id, src,
		); err != nil {
			return err
		}
	}
	return nil
}

// maxImageURL caps a stored image (a remote https URL or a small data: URI the
// app downscales before upload).
const maxImageURL = 400_000

// cleanImageURL keeps an incoming image only when it is empty (cleared), an
// https URL, or a data:image URI under the size cap; anything else keeps the
// stored value so a bad client cannot wipe or bloat a row.
func cleanImageURL(incoming, stored string) string {
	switch {
	case incoming == "":
		return ""
	case len(incoming) > maxImageURL:
		return stored
	case strings.HasPrefix(incoming, "https://"), strings.HasPrefix(incoming, "data:image/"):
		return incoming
	}
	return stored
}
