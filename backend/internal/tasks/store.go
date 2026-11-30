package tasks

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

type Task struct {
	ID         string `json:"id"`
	Name       string `json:"name"`
	Note       string `json:"note"`
	Tag        string `json:"tag"`
	Done       bool   `json:"done"`
	CreatedAt  int64  `json:"created_at"`
	UpdatedTs  int64  `json:"updated_ts"`
	Deleted    bool   `json:"deleted"`
	RowVersion int64  `json:"row_version"`
	// Pointers: a client that predates chores omits them, which keeps the stored value.
	AssigneeID   *string `json:"assignee_id,omitempty"`
	AssigneeName *string `json:"assignee_name,omitempty"`
	Days         *int    `json:"days,omitempty"`
	DoneDays     *string `json:"done_days,omitempty"`
}

const taskCols = `id, name, note, tag, done, created_at, updated_ts, deleted, row_version, assignee_id, assignee_name, days, done_days`

const selectTaskForUpdate = `
SELECT ` + taskCols + `
FROM tasks WHERE id = $1 FOR UPDATE`

const upsertTask = `
INSERT INTO tasks (id, household_id, name, note, tag, done, created_at, updated_ts, deleted, row_version, assignee_id, assignee_name, days, done_days)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, nextval('task_row_version_seq'),
    COALESCE($10, ''), COALESCE($11, ''), COALESCE($12, 0), COALESCE($13, ''))
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name,
    note = EXCLUDED.note,
    tag = EXCLUDED.tag,
    done = EXCLUDED.done,
    created_at = EXCLUDED.created_at,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version,
    assignee_id = COALESCE($10, tasks.assignee_id),
    assignee_name = COALESCE($11, tasks.assignee_name),
    days = COALESCE($12, tasks.days),
    done_days = COALESCE($13, tasks.done_days)`

const selectTasksSinceSQL = `
SELECT ` + taskCols + `
FROM tasks WHERE row_version > $1 ORDER BY row_version`

type SyncResult struct {
	Cursor int64
	Tasks  []Task
}

func (s *Store) SyncTasks(ctx context.Context, householdID string, since int64, muts []Task, kidID string) (SyncResult, error) {
	res := SyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyMutations(ctx, tx, householdID, muts, kidID); err != nil {
			return err
		}

		out, maxVer, err := selectSince(ctx, tx, since)
		if err != nil {
			return err
		}

		res.Tasks = out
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

func applyMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []Task, kidID string) error {
	for _, m := range muts {
		stored, found, err := lockTask(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if kidID != "" {
			var allowed bool
			if m, allowed = kidMutation(stored, found, m, kidID); !allowed {
				continue
			}
		}
		if _, err := tx.Exec(ctx, upsertTask,
			m.ID, householdID, m.Name, m.Note, m.Tag, m.Done, m.CreatedAt, m.UpdatedTs, m.Deleted,
			m.AssigneeID, m.AssigneeName, m.Days, m.DoneDays,
		); err != nil {
			return err
		}
	}
	return nil
}

// kidMutation limits what a kid can do to chores: only tick their own. Ordinary tasks pass.
func kidMutation(stored Task, found bool, m Task, kidID string) (Task, bool) {
	storedChore := found && stored.Days != nil && *stored.Days != 0
	if !storedChore {
		return m, m.Days == nil || *m.Days == 0
	}
	if stored.Deleted || stored.AssigneeID == nil || *stored.AssigneeID != kidID {
		return m, false
	}
	stored.DoneDays, stored.UpdatedTs = m.DoneDays, m.UpdatedTs
	return stored, true
}

func lockTask(ctx context.Context, tx pgx.Tx, id string) (Task, bool, error) {
	d, err := scan(tx.QueryRow(ctx, selectTaskForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Task{}, false, nil
	}
	if err != nil {
		return Task{}, false, err
	}
	return d, true, nil
}

func selectSince(ctx context.Context, tx pgx.Tx, since int64) ([]Task, int64, error) {
	rows, err := tx.Query(ctx, selectTasksSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Task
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

func scan(row scanner) (Task, error) {
	var d Task
	err := row.Scan(&d.ID, &d.Name, &d.Note, &d.Tag, &d.Done, &d.CreatedAt, &d.UpdatedTs, &d.Deleted, &d.RowVersion,
		&d.AssigneeID, &d.AssigneeName, &d.Days, &d.DoneDays)
	return d, err
}
