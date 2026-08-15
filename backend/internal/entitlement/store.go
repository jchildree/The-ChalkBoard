package entitlement

import (
	"context"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

type Entitlement struct {
	Plan      string `json:"plan"`
	Status    string `json:"status"`
	UpdatedTs int64  `json:"updated_ts"`
}

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

const selectEntitlement = `
SELECT plan, status, updated_ts FROM entitlement WHERE household_id = $1`

const upsertEntitlement = `
INSERT INTO entitlement (household_id, plan, status, updated_ts)
VALUES ($1, $2, $3, $4)
ON CONFLICT (household_id) DO UPDATE SET
    plan = EXCLUDED.plan,
    status = EXCLUDED.status,
    updated_ts = EXCLUDED.updated_ts
RETURNING plan, status, updated_ts`

func (s *Store) Get(ctx context.Context, householdID string) (Entitlement, error) {
	ent := Entitlement{Plan: "free", Status: "inactive"}
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		row := tx.QueryRow(ctx, selectEntitlement, householdID)
		e := Entitlement{}
		if scanErr := row.Scan(&e.Plan, &e.Status, &e.UpdatedTs); scanErr != nil {
			if scanErr == pgx.ErrNoRows {
				return nil
			}
			return scanErr
		}
		ent = e
		return nil
	})
	if err != nil {
		return Entitlement{}, err
	}
	return ent, nil
}

func (s *Store) Set(ctx context.Context, householdID, plan, status string, updatedTs int64) (Entitlement, error) {
	var ent Entitlement
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx, upsertEntitlement, householdID, plan, status, updatedTs).Scan(
			&ent.Plan, &ent.Status, &ent.UpdatedTs,
		)
	})
	if err != nil {
		return Entitlement{}, err
	}
	return ent, nil
}
