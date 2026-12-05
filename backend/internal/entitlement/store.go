package entitlement

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

var ErrTokenInUse = errors.New("purchase token belongs to another household")

type Entitlement struct {
	Plan      string `json:"plan"`
	Status    string `json:"status"`
	UpdatedTs int64  `json:"updated_ts"`
	ExpiresTs int64  `json:"expires_ts"`
	Founder   bool   `json:"founder"`
	Token     string `json:"-"`
}

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

const selectEntitlement = `
SELECT plan, status, updated_ts, expires_ts, COALESCE(purchase_token, ''), founder
FROM entitlement WHERE household_id = $1`

const upsertEntitlement = `
INSERT INTO entitlement (household_id, plan, status, updated_ts, expires_ts, purchase_token, founder)
VALUES ($1, $2, $3, $4, $5, NULLIF($6, ''), $7)
ON CONFLICT (household_id) DO UPDATE SET
    plan = EXCLUDED.plan,
    status = EXCLUDED.status,
    updated_ts = EXCLUDED.updated_ts,
    expires_ts = EXCLUDED.expires_ts,
    purchase_token = EXCLUDED.purchase_token,
    founder = EXCLUDED.founder`

func (s *Store) Get(ctx context.Context, householdID string) (Entitlement, error) {
	ent := Entitlement{Plan: "free", Status: "inactive"}
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		row := tx.QueryRow(ctx, selectEntitlement, householdID)
		e := Entitlement{}
		if scanErr := row.Scan(&e.Plan, &e.Status, &e.UpdatedTs, &e.ExpiresTs, &e.Token, &e.Founder); scanErr != nil {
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

func (s *Store) Set(ctx context.Context, householdID string, e Entitlement) (Entitlement, error) {
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		_, execErr := tx.Exec(ctx, upsertEntitlement, householdID, e.Plan, e.Status, e.UpdatedTs, e.ExpiresTs, e.Token, e.Founder)
		return execErr
	})
	var pgErr *pgconn.PgError
	if errors.As(err, &pgErr) && pgErr.Code == "23505" {
		return Entitlement{}, ErrTokenInUse
	}
	if err != nil {
		return Entitlement{}, err
	}
	return e, nil
}
