package mealplan

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
	"github.com/chalkboard/api/internal/recipes"
	"github.com/chalkboard/api/internal/shopping"
)

type Entry struct {
	ID          string `json:"id"`
	HouseholdID string `json:"-"`
	RecipeID    string `json:"recipeId"`
	PlannedDate string `json:"plannedDate"`
	MealType    string `json:"mealType"`
	Servings    int    `json:"servings"`
	UpdatedTs   int64  `json:"updatedTs"`
	Deleted     bool   `json:"deleted"`
	RowVersion  int64  `json:"rowVersion"`
}

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

const entryCols = `id, household_id, recipe_id, planned_date::text, meal_type, servings, updated_ts, deleted, row_version`

const selectEntrySinceSQL = `
SELECT ` + entryCols + `
FROM meal_plan_entries WHERE row_version > $1 ORDER BY row_version`

const selectEntryForUpdate = `
SELECT ` + entryCols + `
FROM meal_plan_entries WHERE id = $1 FOR UPDATE`

const upsertEntry = `
INSERT INTO meal_plan_entries (id, household_id, recipe_id, planned_date, meal_type, servings, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4::date, $5, $6, $7, $8, nextval('meal_plan_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    recipe_id    = EXCLUDED.recipe_id,
    planned_date = EXCLUDED.planned_date,
    meal_type    = EXCLUDED.meal_type,
    servings     = EXCLUDED.servings,
    updated_ts   = EXCLUDED.updated_ts,
    deleted      = EXCLUDED.deleted,
    row_version  = EXCLUDED.row_version`

type SyncResult struct {
	Cursor  int64
	Entries []Entry
}

func (s *Store) Sync(ctx context.Context, householdID string, since int64, muts []Entry) (SyncResult, error) {
	res := SyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyMutations(ctx, tx, householdID, muts); err != nil {
			return err
		}

		out, maxVer, err := selectSince(ctx, tx, since)
		if err != nil {
			return err
		}
		res.Entries = out
		if maxVer > res.Cursor {
			res.Cursor = maxVer
		}
		return nil
	})
	if err != nil {
		return SyncResult{Cursor: since}, err
	}
	return res, nil
}

func applyMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []Entry) error {
	for _, m := range muts {
		stored, found, err := lockEntry(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertEntry,
			m.ID, householdID, m.RecipeID, m.PlannedDate, m.MealType, m.Servings, m.UpdatedTs, m.Deleted,
		); err != nil {
			return err
		}
	}
	return nil
}

func lockEntry(ctx context.Context, tx pgx.Tx, id string) (Entry, bool, error) {
	e, err := scanEntry(tx.QueryRow(ctx, selectEntryForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Entry{}, false, nil
	}
	if err != nil {
		return Entry{}, false, err
	}
	return e, true, nil
}

func selectSince(ctx context.Context, tx pgx.Tx, since int64) ([]Entry, int64, error) {
	rows, err := tx.Query(ctx, selectEntrySinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Entry
	var maxVer int64
	for rows.Next() {
		e, err := scanEntry(rows)
		if err != nil {
			return nil, 0, err
		}
		out = append(out, e)
		if e.RowVersion > maxVer {
			maxVer = e.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}

type scanner interface {
	Scan(dest ...any) error
}

func scanEntry(row scanner) (Entry, error) {
	var e Entry
	err := row.Scan(
		&e.ID, &e.HouseholdID, &e.RecipeID, &e.PlannedDate,
		&e.MealType, &e.Servings, &e.UpdatedTs, &e.Deleted, &e.RowVersion,
	)
	return e, err
}

const shoppingListSQL = `
SELECT r.cook_source, m.servings
FROM meal_plan_entries m
JOIN recipes r ON r.id = m.recipe_id
WHERE m.planned_date >= $1::date
  AND m.planned_date <= $2::date
  AND m.deleted = false
  AND r.deleted = false`

func (s *Store) ShoppingList(ctx context.Context, householdID string, startDate, endDate string) (shopping.Result, error) {
	var sources []shopping.Source

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		rows, err := tx.Query(ctx, shoppingListSQL, startDate, endDate)
		if err != nil {
			return err
		}
		defer rows.Close()

		for rows.Next() {
			var cookSource string
			var servings int
			if err := rows.Scan(&cookSource, &servings); err != nil {
				return err
			}
			scale := float64(servings)
			if scale <= 0 {
				scale = 1
			}
			parsed, err := recipes.Parse(cookSource)
			if err != nil || parsed.Servings <= 0 {
				sources = append(sources, shopping.Source{CookSource: cookSource, Scale: 1})
				continue
			}
			sources = append(sources, shopping.Source{
				CookSource: cookSource,
				Scale:      scale / float64(parsed.Servings),
			})
		}
		return rows.Err()
	})
	if err != nil {
		return shopping.Result{}, err
	}

	aisleMap := defaultAisleMap()
	return shopping.Aggregate(sources, 1, aisleMap), nil
}

func defaultAisleMap() map[string]string {
	return map[string]string{
		"milk":   "Dairy",
		"butter": "Dairy",
		"eggs":   "Produce",
	}
}
