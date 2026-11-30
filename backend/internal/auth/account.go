package auth

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"

	"github.com/chalkboard/api/internal/db"
)

// DeleteAccount permanently removes the caller's own account after checking their password.
// A household cannot be left without an admin, so when the last admin leaves, the household
// and everything in it go too. Reports whether that happened.
func (s *Store) DeleteAccount(ctx context.Context, householdID, userID, password string) (bool, error) {
	var householdDeleted bool
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		admins, err := lockAdminCount(ctx, tx)
		if err != nil {
			return err
		}
		var role string
		var hash *string
		err = tx.QueryRow(ctx, "SELECT role, password_hash FROM users WHERE id = $1", userID).Scan(&role, &hash)
		if errors.Is(err, pgx.ErrNoRows) {
			return ErrNotFound
		}
		if err != nil {
			return err
		}
		if hash == nil || !CheckPassword(*hash, password) {
			return ErrInvalidCredentials
		}
		if role == "admin" && admins <= 1 {
			householdDeleted = true
			// Every household table cascades from this row.
			_, err = tx.Exec(ctx, "DELETE FROM households WHERE id = $1", householdID)
			return err
		}
		return deleteUser(ctx, tx, userID)
	})
	return householdDeleted, err
}

// deleteUser removes one person. Sessions cascade; step history has no foreign key to users,
// so it is removed by hand.
func deleteUser(ctx context.Context, tx pgx.Tx, userID string) error {
	if _, err := tx.Exec(ctx, "DELETE FROM health_logs WHERE user_id = $1", userID); err != nil {
		return err
	}
	_, err := tx.Exec(ctx, "DELETE FROM users WHERE id = $1", userID)
	return err
}
