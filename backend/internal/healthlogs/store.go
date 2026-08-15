package healthlogs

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

type Walk struct {
	ID         string  `json:"id"`
	Day        string  `json:"day"`
	Miles      float64 `json:"miles"`
	LoggedAt   int64   `json:"logged_at"`
	UpdatedTs  int64   `json:"updated_ts"`
	Deleted    bool    `json:"deleted"`
	RowVersion int64   `json:"row_version"`
}

type Weight struct {
	ID         string  `json:"id"`
	WeightLbs  float64 `json:"weight_lbs"`
	LoggedAt   int64   `json:"logged_at"`
	UpdatedTs  int64   `json:"updated_ts"`
	Deleted    bool    `json:"deleted"`
	RowVersion int64   `json:"row_version"`
}

type SyncResult struct {
	CursorWalks   int64
	Walks         []Walk
	CursorWeights int64
	Weights       []Weight
}

func (s *Store) Sync(ctx context.Context, householdID string, sinceWalks, sinceWeights int64, walks []Walk, weights []Weight) (SyncResult, error) {
	res := SyncResult{CursorWalks: sinceWalks, CursorWeights: sinceWeights}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyWalks(ctx, tx, householdID, walks); err != nil {
			return err
		}
		if err := applyWeights(ctx, tx, householdID, weights); err != nil {
			return err
		}

		outWalks, maxWalk, err := selectWalks(ctx, tx, sinceWalks)
		if err != nil {
			return err
		}
		res.Walks = outWalks
		if maxWalk > res.CursorWalks {
			res.CursorWalks = maxWalk
		}

		outWeights, maxWeight, err := selectWeights(ctx, tx, sinceWeights)
		if err != nil {
			return err
		}
		res.Weights = outWeights
		if maxWeight > res.CursorWeights {
			res.CursorWeights = maxWeight
		}
		return nil
	})
	if err != nil {
		return SyncResult{CursorWalks: sinceWalks, CursorWeights: sinceWeights}, err
	}
	return res, nil
}

const upsertWalk = `
INSERT INTO walk_entries (id, household_id, day, miles, logged_at, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, nextval('walk_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    day = EXCLUDED.day, miles = EXCLUDED.miles, logged_at = EXCLUDED.logged_at,
    updated_ts = EXCLUDED.updated_ts, deleted = EXCLUDED.deleted, row_version = EXCLUDED.row_version`

func applyWalks(ctx context.Context, tx pgx.Tx, householdID string, muts []Walk) error {
	for _, m := range muts {
		var storedTs int64
		err := tx.QueryRow(ctx, "SELECT updated_ts FROM walk_entries WHERE id = $1 FOR UPDATE", m.ID).Scan(&storedTs)
		found := !errors.Is(err, pgx.ErrNoRows)
		if err != nil && found {
			return err
		}
		if found && m.UpdatedTs <= storedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertWalk, m.ID, householdID, m.Day, m.Miles, m.LoggedAt, m.UpdatedTs, m.Deleted); err != nil {
			return err
		}
	}
	return nil
}

const upsertWeight = `
INSERT INTO weight_entries (id, household_id, weight_lbs, logged_at, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, nextval('weight_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    weight_lbs = EXCLUDED.weight_lbs, logged_at = EXCLUDED.logged_at,
    updated_ts = EXCLUDED.updated_ts, deleted = EXCLUDED.deleted, row_version = EXCLUDED.row_version`

func applyWeights(ctx context.Context, tx pgx.Tx, householdID string, muts []Weight) error {
	for _, m := range muts {
		var storedTs int64
		err := tx.QueryRow(ctx, "SELECT updated_ts FROM weight_entries WHERE id = $1 FOR UPDATE", m.ID).Scan(&storedTs)
		found := !errors.Is(err, pgx.ErrNoRows)
		if err != nil && found {
			return err
		}
		if found && m.UpdatedTs <= storedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertWeight, m.ID, householdID, m.WeightLbs, m.LoggedAt, m.UpdatedTs, m.Deleted); err != nil {
			return err
		}
	}
	return nil
}

func selectWalks(ctx context.Context, tx pgx.Tx, since int64) ([]Walk, int64, error) {
	rows, err := tx.Query(ctx, "SELECT id, day, miles, logged_at, updated_ts, deleted, row_version FROM walk_entries WHERE row_version > $1 ORDER BY row_version", since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Walk
	var maxVer int64
	for rows.Next() {
		var w Walk
		if err := rows.Scan(&w.ID, &w.Day, &w.Miles, &w.LoggedAt, &w.UpdatedTs, &w.Deleted, &w.RowVersion); err != nil {
			return nil, 0, err
		}
		out = append(out, w)
		if w.RowVersion > maxVer {
			maxVer = w.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}

func selectWeights(ctx context.Context, tx pgx.Tx, since int64) ([]Weight, int64, error) {
	rows, err := tx.Query(ctx, "SELECT id, weight_lbs, logged_at, updated_ts, deleted, row_version FROM weight_entries WHERE row_version > $1 ORDER BY row_version", since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Weight
	var maxVer int64
	for rows.Next() {
		var w Weight
		if err := rows.Scan(&w.ID, &w.WeightLbs, &w.LoggedAt, &w.UpdatedTs, &w.Deleted, &w.RowVersion); err != nil {
			return nil, 0, err
		}
		out = append(out, w)
		if w.RowVersion > maxVer {
			maxVer = w.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}
