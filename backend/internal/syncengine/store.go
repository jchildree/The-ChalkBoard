package syncengine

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

const selectItemForUpdate = `
SELECT id, name, name_ts, checked, checked_ts, quantity, quantity_ts, deleted, deleted_ts, row_version
FROM items WHERE id = $1 FOR UPDATE`

const upsertItem = `
INSERT INTO items (id, household_id, name, name_ts, checked, checked_ts, quantity, quantity_ts, deleted, deleted_ts, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, nextval('item_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name, name_ts = EXCLUDED.name_ts,
    checked = EXCLUDED.checked, checked_ts = EXCLUDED.checked_ts,
    quantity = EXCLUDED.quantity, quantity_ts = EXCLUDED.quantity_ts,
    deleted = EXCLUDED.deleted, deleted_ts = EXCLUDED.deleted_ts,
    row_version = EXCLUDED.row_version`

const selectSince = `
SELECT id, name, name_ts, checked, checked_ts, quantity, quantity_ts, deleted, deleted_ts, row_version
FROM items WHERE row_version > $1 ORDER BY row_version`

// Sync applies muts under the caller's household in one tx (per-field LWW merge
// against locked stored rows), then returns every household row with
// row_version > since. cursor is the max row_version returned, or since if the
// result is empty (an idempotent replay leaves the cursor unmoved).
func (s *Store) Sync(ctx context.Context, householdID string, since int64, muts []Item) (int64, []Item, error) {
	var items []Item
	cursor := since

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		for _, m := range muts {
			stored, found, err := lockItem(ctx, tx, m.ID)
			if err != nil {
				return err
			}

			var next Item
			if !found {
				next = m
			} else {
				merged, changed := mergeItem(stored, m)
				if !changed {
					continue
				}
				next = merged
			}

			if _, err := tx.Exec(ctx, upsertItem,
				next.ID, householdID, next.Name, next.NameTs, next.Checked, next.CheckedTs,
				next.Quantity, next.QuantityTs, next.Deleted, next.DeletedTs,
			); err != nil {
				return err
			}
		}

		rows, err := tx.Query(ctx, selectSince, since)
		if err != nil {
			return err
		}
		defer rows.Close()

		for rows.Next() {
			var it Item
			if err := rows.Scan(
				&it.ID, &it.Name, &it.NameTs, &it.Checked, &it.CheckedTs,
				&it.Quantity, &it.QuantityTs, &it.Deleted, &it.DeletedTs, &it.RowVersion,
			); err != nil {
				return err
			}
			items = append(items, it)
			if it.RowVersion > cursor {
				cursor = it.RowVersion
			}
		}
		return rows.Err()
	})
	if err != nil {
		return since, nil, err
	}

	return cursor, items, nil
}

func lockItem(ctx context.Context, tx pgx.Tx, id string) (Item, bool, error) {
	var it Item
	err := tx.QueryRow(ctx, selectItemForUpdate, id).Scan(
		&it.ID, &it.Name, &it.NameTs, &it.Checked, &it.CheckedTs,
		&it.Quantity, &it.QuantityTs, &it.Deleted, &it.DeletedTs, &it.RowVersion,
	)
	if errors.Is(err, pgx.ErrNoRows) {
		return Item{}, false, nil
	}
	if err != nil {
		return Item{}, false, err
	}
	return it, true, nil
}
