package shopping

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

// GetAisleConf returns the household's stored aisle.conf, or DefaultAisleConf
// when no row exists.
func (s *Store) GetAisleConf(ctx context.Context, householdID string) (string, error) {
	conf := DefaultAisleConf
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		var stored string
		err := tx.QueryRow(ctx, `SELECT conf FROM household_aisles WHERE household_id = $1`, householdID).Scan(&stored)
		if errors.Is(err, pgx.ErrNoRows) {
			return nil
		}
		if err != nil {
			return err
		}
		conf = stored
		return nil
	})
	if err != nil {
		return "", err
	}
	return conf, nil
}

// LearnAisle files name under aisle in the household's stored aisle map. It starts
// from the stored map only (not the default), so defaults stay overridable.
func (s *Store) LearnAisle(ctx context.Context, householdID, name, aisle string) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		var stored string
		err := tx.QueryRow(ctx, `SELECT conf FROM household_aisles WHERE household_id = $1 FOR UPDATE`, householdID).Scan(&stored)
		if err != nil && !errors.Is(err, pgx.ErrNoRows) {
			return err
		}
		_, err = tx.Exec(ctx, `
INSERT INTO household_aisles (household_id, conf) VALUES ($1, $2)
ON CONFLICT (household_id) DO UPDATE SET conf = EXCLUDED.conf`, householdID, AssignAisle(stored, name, aisle))
		return err
	})
}

func (s *Store) SetAisleConf(ctx context.Context, householdID, conf string) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		_, err := tx.Exec(ctx, `
INSERT INTO household_aisles (household_id, conf) VALUES ($1, $2)
ON CONFLICT (household_id) DO UPDATE SET conf = EXCLUDED.conf`, householdID, conf)
		return err
	})
}

// CookSourcesByID returns the cook_source for each requested recipe id that
// exists and is not deleted, keyed by id.
func (s *Store) CookSourcesByID(ctx context.Context, householdID string, ids []string) (map[string]string, error) {
	out := make(map[string]string)
	if len(ids) == 0 {
		return out, nil
	}
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		rows, err := tx.Query(ctx,
			`SELECT id, cook_source FROM recipes WHERE id = ANY($1) AND deleted = false`, ids)
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			var id, src string
			if err := rows.Scan(&id, &src); err != nil {
				return err
			}
			out[id] = src
		}
		return rows.Err()
	})
	if err != nil {
		return nil, err
	}
	return out, nil
}
