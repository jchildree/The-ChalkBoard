package shoplist

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

type Item struct {
	ID          string `json:"id"`
	HouseholdID string `json:"-"`
	Name        string `json:"name"`
	Quantity    string `json:"quantity"`
	Aisle       string `json:"aisle"`
	Checked     bool   `json:"checked"`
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

const itemCols = `id, household_id, name, quantity, aisle, checked, updated_ts, deleted, row_version`

const selectSinceSQL = `
SELECT ` + itemCols + `
FROM shopping_list_items WHERE row_version > $1 ORDER BY row_version`

const selectForUpdateSQL = `
SELECT ` + itemCols + `
FROM shopping_list_items WHERE id = $1 FOR UPDATE`

const upsertSQL = `
INSERT INTO shopping_list_items (id, household_id, name, quantity, aisle, checked, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, nextval('shopping_list_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    name        = EXCLUDED.name,
    quantity    = EXCLUDED.quantity,
    aisle       = EXCLUDED.aisle,
    checked     = EXCLUDED.checked,
    updated_ts  = EXCLUDED.updated_ts,
    deleted     = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version`

type SyncResult struct {
	Cursor int64
	Items  []Item
}

// Sync applies last-write-wins mutations (by updated_ts) then returns every
// item whose row_version is past the cursor.
func (s *Store) Sync(ctx context.Context, householdID string, since int64, muts []Item) (SyncResult, error) {
	res := SyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		for _, m := range muts {
			stored, found, err := lockItem(ctx, tx, m.ID)
			if err != nil {
				return err
			}
			if found && m.UpdatedTs <= stored.UpdatedTs {
				continue
			}
			if _, err := tx.Exec(ctx, upsertSQL,
				m.ID, householdID, m.Name, m.Quantity, m.Aisle, m.Checked, m.UpdatedTs, m.Deleted,
			); err != nil {
				return err
			}
		}

		rows, err := tx.Query(ctx, selectSinceSQL, since)
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			it, err := scanItem(rows)
			if err != nil {
				return err
			}
			res.Items = append(res.Items, it)
			if it.RowVersion > res.Cursor {
				res.Cursor = it.RowVersion
			}
		}
		return rows.Err()
	})
	if err != nil {
		return SyncResult{Cursor: since}, err
	}
	return res, nil
}

func lockItem(ctx context.Context, tx pgx.Tx, id string) (Item, bool, error) {
	it, err := scanItem(tx.QueryRow(ctx, selectForUpdateSQL, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Item{}, false, nil
	}
	if err != nil {
		return Item{}, false, err
	}
	return it, true, nil
}

type scanner interface {
	Scan(dest ...any) error
}

func scanItem(row scanner) (Item, error) {
	var it Item
	err := row.Scan(
		&it.ID, &it.HouseholdID, &it.Name, &it.Quantity, &it.Aisle,
		&it.Checked, &it.UpdatedTs, &it.Deleted, &it.RowVersion,
	)
	return it, err
}
