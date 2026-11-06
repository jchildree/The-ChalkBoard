package requests

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

// ErrKidCannotDecide means a kid tried to approve, decline, or otherwise change
// the status of a request. Only adults and admins decide.
var ErrKidCannotDecide = errors.New("kids cannot change request status")

const (
	statusPending = "pending"
	roleKid       = "kid"
)

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

type Request struct {
	ID          string `json:"id"`
	Text        string `json:"text"`
	RequestedBy string `json:"requested_by"`
	Status      string `json:"status"`
	UpdatedTs   int64  `json:"updated_ts"`
	Deleted     bool   `json:"deleted"`
	RowVersion  int64  `json:"row_version"`
}

const requestCols = `id, text, requested_by, status, updated_ts, deleted, row_version`

const selectRequestForUpdate = `
SELECT ` + requestCols + `
FROM kid_requests WHERE id = $1 FOR UPDATE`

const upsertRequest = `
INSERT INTO kid_requests (id, household_id, text, requested_by, status, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, nextval('request_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    text = EXCLUDED.text,
    requested_by = EXCLUDED.requested_by,
    status = EXCLUDED.status,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version`

const selectRequestsSinceSQL = `
SELECT ` + requestCols + `
FROM kid_requests WHERE row_version > $1 ORDER BY row_version`

type SyncResult struct {
	Cursor   int64
	Requests []Request
}

func (s *Store) SyncRequests(ctx context.Context, householdID, role string, since int64, muts []Request) (SyncResult, error) {
	res := SyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyMutations(ctx, tx, householdID, role, muts); err != nil {
			return err
		}

		out, maxVer, err := selectSince(ctx, tx, since)
		if err != nil {
			return err
		}

		res.Requests = out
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

func applyMutations(ctx context.Context, tx pgx.Tx, householdID, role string, muts []Request) error {
	for _, m := range muts {
		stored, found, err := lockRequest(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if role == roleKid && kidChangesStatus(m, stored, found) {
			return ErrKidCannotDecide
		}
		if _, err := tx.Exec(ctx, upsertRequest,
			m.ID, householdID, m.Text, m.RequestedBy, m.Status, m.UpdatedTs, m.Deleted,
		); err != nil {
			return err
		}
	}
	return nil
}

// kidChangesStatus reports whether a kid mutation would create a request that
// is not pending or move an existing request off its stored status.
func kidChangesStatus(m, stored Request, found bool) bool {
	if found {
		return m.Status != stored.Status
	}
	return m.Status != statusPending
}

func lockRequest(ctx context.Context, tx pgx.Tx, id string) (Request, bool, error) {
	rc, err := scan(tx.QueryRow(ctx, selectRequestForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Request{}, false, nil
	}
	if err != nil {
		return Request{}, false, err
	}
	return rc, true, nil
}

func selectSince(ctx context.Context, tx pgx.Tx, since int64) ([]Request, int64, error) {
	rows, err := tx.Query(ctx, selectRequestsSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Request
	var maxVer int64
	for rows.Next() {
		rc, err := scan(rows)
		if err != nil {
			return nil, 0, err
		}
		out = append(out, rc)
		if rc.RowVersion > maxVer {
			maxVer = rc.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}

type scanner interface {
	Scan(dest ...any) error
}

func scan(row scanner) (Request, error) {
	var rc Request
	err := row.Scan(
		&rc.ID, &rc.Text, &rc.RequestedBy, &rc.Status,
		&rc.UpdatedTs, &rc.Deleted, &rc.RowVersion,
	)
	return rc, err
}
