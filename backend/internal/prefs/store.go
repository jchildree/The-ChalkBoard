package prefs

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

type Allergens struct {
	Allergens string `json:"allergens"`
	UpdatedTs int64  `json:"updated_ts"`
}

const selectAllergensForUpdate = `
SELECT allergens, updated_ts FROM household_allergens WHERE household_id = $1 FOR UPDATE`

const upsertAllergens = `
INSERT INTO household_allergens (household_id, allergens, updated_ts)
VALUES ($1, $2, $3)
ON CONFLICT (household_id) DO UPDATE SET
    allergens = EXCLUDED.allergens,
    updated_ts = EXCLUDED.updated_ts`

func (s *Store) SyncAllergens(ctx context.Context, householdID string, incoming Allergens) (Allergens, error) {
	var winner Allergens

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		stored, found, err := lock(ctx, tx, householdID)
		if err != nil {
			return err
		}

		if !found || incoming.UpdatedTs > stored.UpdatedTs {
			if _, err := tx.Exec(ctx, upsertAllergens, householdID, incoming.Allergens, incoming.UpdatedTs); err != nil {
				return err
			}
			winner = incoming
			return nil
		}

		winner = stored
		return nil
	})
	if err != nil {
		return Allergens{}, err
	}

	return winner, nil
}

func lock(ctx context.Context, tx pgx.Tx, householdID string) (Allergens, bool, error) {
	var a Allergens
	err := tx.QueryRow(ctx, selectAllergensForUpdate, householdID).Scan(&a.Allergens, &a.UpdatedTs)
	if errors.Is(err, pgx.ErrNoRows) {
		return Allergens{}, false, nil
	}
	if err != nil {
		return Allergens{}, false, err
	}
	return a, true, nil
}
