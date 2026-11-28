package pantry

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

type Item struct {
	ID         string `json:"id"`
	Name       string `json:"name"`
	Category   string `json:"category"`
	Quantity   int    `json:"quantity"`
	UpdatedTs  int64  `json:"updated_ts"`
	Deleted    bool   `json:"deleted"`
	RowVersion int64  `json:"row_version"`
}

const itemCols = `id, name, category, quantity, updated_ts, deleted, row_version`

const selectItemForUpdate = `
SELECT ` + itemCols + `
FROM pantry_items WHERE id = $1 FOR UPDATE`

const upsertItem = `
INSERT INTO pantry_items (id, household_id, name, category, quantity, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, nextval('pantry_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name,
    category = EXCLUDED.category,
    quantity = EXCLUDED.quantity,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version`

const selectItemsSinceSQL = `
SELECT ` + itemCols + `
FROM pantry_items WHERE row_version > $1 ORDER BY row_version`

type SyncResult struct {
	Cursor int64
	Items  []Item
}

func (s *Store) SyncItems(ctx context.Context, householdID string, since int64, muts []Item) (SyncResult, error) {
	res := SyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyMutations(ctx, tx, householdID, muts); err != nil {
			return err
		}

		out, maxVer, err := selectSince(ctx, tx, since)
		if err != nil {
			return err
		}

		res.Items = out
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

func applyMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []Item) error {
	for _, m := range muts {
		stored, found, err := lockItem(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertItem,
			m.ID, householdID, m.Name, m.Category, m.Quantity, m.UpdatedTs, m.Deleted,
		); err != nil {
			return err
		}
	}
	return nil
}

func lockItem(ctx context.Context, tx pgx.Tx, id string) (Item, bool, error) {
	d, err := scan(tx.QueryRow(ctx, selectItemForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Item{}, false, nil
	}
	if err != nil {
		return Item{}, false, err
	}
	return d, true, nil
}

func selectSince(ctx context.Context, tx pgx.Tx, since int64) ([]Item, int64, error) {
	rows, err := tx.Query(ctx, selectItemsSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Item
	var maxVer int64
	for rows.Next() {
		d, err := scan(rows)
		if err != nil {
			return nil, 0, err
		}
		out = append(out, d)
		if d.RowVersion > maxVer {
			maxVer = d.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}

type scanner interface {
	Scan(dest ...any) error
}

func scan(row scanner) (Item, error) {
	var d Item
	err := row.Scan(&d.ID, &d.Name, &d.Category, &d.Quantity, &d.UpdatedTs, &d.Deleted, &d.RowVersion)
	return d, err
}
