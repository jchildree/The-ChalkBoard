package workouts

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

type Workout struct {
	ID         string `json:"id"`
	Name       string `json:"name"`
	Day        string `json:"day"`
	Minutes    int    `json:"minutes"`
	Notes      string `json:"notes"`
	LoggedAt   int64  `json:"logged_at"`
	UpdatedTs  int64  `json:"updated_ts"`
	Deleted    bool   `json:"deleted"`
	RowVersion int64  `json:"row_version"`
}

const workoutCols = `id, name, day, minutes, notes, logged_at, updated_ts, deleted, row_version`

const selectWorkoutForUpdate = `
SELECT ` + workoutCols + `
FROM workouts WHERE id = $1 FOR UPDATE`

const upsertWorkout = `
INSERT INTO workouts (id, household_id, name, day, minutes, notes, logged_at, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, nextval('workout_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name,
    day = EXCLUDED.day,
    minutes = EXCLUDED.minutes,
    notes = EXCLUDED.notes,
    logged_at = EXCLUDED.logged_at,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version`

const selectWorkoutsSinceSQL = `
SELECT ` + workoutCols + `
FROM workouts WHERE row_version > $1 ORDER BY row_version`

type SyncResult struct {
	Cursor   int64
	Workouts []Workout
}

func (s *Store) SyncWorkouts(ctx context.Context, householdID string, since int64, muts []Workout) (SyncResult, error) {
	res := SyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyMutations(ctx, tx, householdID, muts); err != nil {
			return err
		}

		out, maxVer, err := selectSince(ctx, tx, since)
		if err != nil {
			return err
		}

		res.Workouts = out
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

func applyMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []Workout) error {
	for _, m := range muts {
		stored, found, err := lockWorkout(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertWorkout,
			m.ID, householdID, m.Name, m.Day, m.Minutes, m.Notes, m.LoggedAt, m.UpdatedTs, m.Deleted,
		); err != nil {
			return err
		}
	}
	return nil
}

func lockWorkout(ctx context.Context, tx pgx.Tx, id string) (Workout, bool, error) {
	d, err := scan(tx.QueryRow(ctx, selectWorkoutForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Workout{}, false, nil
	}
	if err != nil {
		return Workout{}, false, err
	}
	return d, true, nil
}

func selectSince(ctx context.Context, tx pgx.Tx, since int64) ([]Workout, int64, error) {
	rows, err := tx.Query(ctx, selectWorkoutsSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Workout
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

func scan(row scanner) (Workout, error) {
	var d Workout
	err := row.Scan(&d.ID, &d.Name, &d.Day, &d.Minutes, &d.Notes, &d.LoggedAt, &d.UpdatedTs, &d.Deleted, &d.RowVersion)
	return d, err
}
