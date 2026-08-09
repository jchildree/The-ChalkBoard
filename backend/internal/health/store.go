package health

import (
	"context"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

type HealthLog struct {
	UserID     string `json:"user_id"`
	Day        string `json:"day"`
	Steps      int    `json:"steps"`
	ActiveKcal int    `json:"active_kcal"`
	ActiveMin  int    `json:"active_min"`
}

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

const upsertSteps = `
INSERT INTO health_logs (household_id, user_id, day, steps, active_kcal, active_min, updated_at)
VALUES ($1, $2, $3, $4, $5, $6, $7)
ON CONFLICT (household_id, user_id, day) DO UPDATE SET
    steps = EXCLUDED.steps,
    active_kcal = EXCLUDED.active_kcal,
    active_min = EXCLUDED.active_min,
    updated_at = EXCLUDED.updated_at
RETURNING user_id, day, steps, active_kcal, active_min`

const selectSince = `
SELECT user_id, day, steps, active_kcal, active_min
FROM health_logs WHERE day >= $1 ORDER BY day`

func (s *Store) UpsertSteps(ctx context.Context, householdID, userID, day string, steps, kcal, min int, updatedAt int64) (HealthLog, error) {
	var log HealthLog
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx, upsertSteps, householdID, userID, day, steps, kcal, min, updatedAt).Scan(
			&log.UserID, &log.Day, &log.Steps, &log.ActiveKcal, &log.ActiveMin,
		)
	})
	if err != nil {
		return HealthLog{}, err
	}
	return log, nil
}

func (s *Store) ListSince(ctx context.Context, householdID, since string) ([]HealthLog, error) {
	var logs []HealthLog
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		rows, err := tx.Query(ctx, selectSince, since)
		if err != nil {
			return err
		}
		defer rows.Close()

		for rows.Next() {
			var l HealthLog
			if err := rows.Scan(&l.UserID, &l.Day, &l.Steps, &l.ActiveKcal, &l.ActiveMin); err != nil {
				return err
			}
			logs = append(logs, l)
		}
		return rows.Err()
	})
	if err != nil {
		return nil, err
	}
	return logs, nil
}
