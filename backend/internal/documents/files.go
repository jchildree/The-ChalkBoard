package documents

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"

	"github.com/chalkboard/api/internal/db"
)

// SaveFile stores an attachment. Repeating an upload is a no-op.
// ponytail: bytes are never deleted when an attachment or document is removed;
// add a cleanup of unreferenced ids if storage matters.
func (s *Store) SaveFile(ctx context.Context, householdID, id string, data []byte) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		_, err := tx.Exec(ctx,
			`INSERT INTO document_files (household_id, id, data) VALUES ($1, $2, $3) ON CONFLICT DO NOTHING`,
			householdID, id, data)
		return err
	})
}

// LoadFile returns the attachment bytes, or found=false when this household has none.
func (s *Store) LoadFile(ctx context.Context, householdID, id string) (data []byte, found bool, err error) {
	err = db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		scanErr := tx.QueryRow(ctx, `SELECT data FROM document_files WHERE id = $1`, id).Scan(&data)
		if errors.Is(scanErr, pgx.ErrNoRows) {
			return nil
		}
		found = scanErr == nil
		return scanErr
	})
	return data, found, err
}
