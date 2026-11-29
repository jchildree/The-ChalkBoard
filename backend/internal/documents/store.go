package documents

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

type Document struct {
	ID         string `json:"id"`
	Kind       string `json:"kind"`
	Status     string `json:"status"`
	Title      string `json:"title"`
	CapturedAt int64  `json:"captured_at"`
	UpdatedTs  int64  `json:"updated_ts"`
	Deleted    bool   `json:"deleted"`
	RowVersion int64  `json:"row_version"`
	// Pointers: a client that predates these fields omits them, which keeps the stored value.
	Description *string `json:"description,omitempty"`
	Files       *string `json:"files,omitempty"`
}

const documentCols = `id, kind, status, title, captured_at, updated_ts, deleted, row_version, description, files`

const selectDocumentForUpdate = `
SELECT ` + documentCols + `
FROM documents WHERE id = $1 FOR UPDATE`

const upsertDocument = `
INSERT INTO documents (id, household_id, kind, status, title, captured_at, updated_ts, deleted, row_version, description, files)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, nextval('document_row_version_seq'), COALESCE($9, ''), COALESCE($10, '[]'))
ON CONFLICT (id) DO UPDATE SET
    kind = EXCLUDED.kind,
    status = EXCLUDED.status,
    title = EXCLUDED.title,
    captured_at = EXCLUDED.captured_at,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version,
    description = COALESCE($9, documents.description),
    files = COALESCE($10, documents.files)`

const selectDocumentsSinceSQL = `
SELECT ` + documentCols + `
FROM documents WHERE row_version > $1 ORDER BY row_version`

type SyncResult struct {
	Cursor    int64
	Documents []Document
}

func (s *Store) SyncDocuments(ctx context.Context, householdID string, since int64, muts []Document) (SyncResult, error) {
	res := SyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyMutations(ctx, tx, householdID, muts); err != nil {
			return err
		}

		out, maxVer, err := selectSince(ctx, tx, since)
		if err != nil {
			return err
		}

		res.Documents = out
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

func applyMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []Document) error {
	for _, m := range muts {
		stored, found, err := lockDocument(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertDocument,
			m.ID, householdID, m.Kind, m.Status, m.Title, m.CapturedAt, m.UpdatedTs, m.Deleted, m.Description, m.Files,
		); err != nil {
			return err
		}
	}
	return nil
}

func lockDocument(ctx context.Context, tx pgx.Tx, id string) (Document, bool, error) {
	d, err := scan(tx.QueryRow(ctx, selectDocumentForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Document{}, false, nil
	}
	if err != nil {
		return Document{}, false, err
	}
	return d, true, nil
}

func selectSince(ctx context.Context, tx pgx.Tx, since int64) ([]Document, int64, error) {
	rows, err := tx.Query(ctx, selectDocumentsSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Document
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

func scan(row scanner) (Document, error) {
	var d Document
	err := row.Scan(&d.ID, &d.Kind, &d.Status, &d.Title, &d.CapturedAt, &d.UpdatedTs, &d.Deleted, &d.RowVersion, &d.Description, &d.Files)
	return d, err
}
