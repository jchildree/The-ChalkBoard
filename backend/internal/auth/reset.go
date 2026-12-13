package auth

import (
	"context"
	"crypto/rand"
	"crypto/subtle"
	"errors"
	"fmt"
	"math/big"

	"github.com/jackc/pgx/v5"

	"github.com/chalkboard/api/internal/db"
)

// ResetCodeMinutes is how long an emailed code works.
const ResetCodeMinutes = 15

const maxResetGuesses = 5

var ErrBadResetCode = errors.New("wrong or expired code")

func (s *Store) lookupUser(ctx context.Context, email string) (userID, householdID string, err error) {
	var hash *string
	err = s.pool.QueryRow(ctx, "SELECT user_id, household_id, password_hash FROM login_lookup($1)", email).
		Scan(&userID, &householdID, &hash)
	return userID, householdID, err
}

// StartPasswordReset returns a new code to email, or "" when none should be sent: no such
// account, or one was sent less than a minute ago.
func (s *Store) StartPasswordReset(ctx context.Context, email string) (string, error) {
	userID, householdID, err := s.lookupUser(ctx, email)
	if errors.Is(err, pgx.ErrNoRows) {
		return "", nil
	}
	if err != nil {
		return "", err
	}
	n, err := rand.Int(rand.Reader, big.NewInt(1_000_000))
	if err != nil {
		return "", err
	}
	code := fmt.Sprintf("%06d", n.Int64())

	err = db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		tag, err := tx.Exec(ctx, `
INSERT INTO password_resets AS r (user_id, household_id, code_hash, sent_at, window_start)
VALUES ($1, $2, $3, now(), now())
ON CONFLICT (user_id) DO UPDATE SET
    code_hash = EXCLUDED.code_hash,
    sent_at = now(),
    attempts = CASE WHEN r.window_start < now() - interval '1 hour' THEN 0 ELSE r.attempts END,
    window_start = CASE WHEN r.window_start < now() - interval '1 hour' THEN now() ELSE r.window_start END
WHERE r.sent_at < now() - interval '1 minute'`, userID, householdID, HashToken(code))
		if err == nil && tag.RowsAffected() == 0 {
			code = ""
		}
		return err
	})
	if err != nil {
		return "", err
	}
	return code, nil
}

// ResetPassword sets a new password for the holder of a current code and signs out every device.
func (s *Store) ResetPassword(ctx context.Context, email, code, newPassword string) error {
	userID, householdID, err := s.lookupUser(ctx, email)
	if errors.Is(err, pgx.ErrNoRows) {
		return ErrBadResetCode
	}
	if err != nil {
		return err
	}
	hash, err := HashPassword(newPassword)
	if err != nil {
		return err
	}
	ok := false
	// A wrong guess must commit so it is counted, so it is not returned as a tx error.
	err = db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		var stored string
		var attempts int
		var current bool
		err := tx.QueryRow(ctx,
			`SELECT code_hash, attempts, sent_at > now() - make_interval(mins => $2)
			 FROM password_resets WHERE user_id = $1 FOR UPDATE`, userID, ResetCodeMinutes,
		).Scan(&stored, &attempts, &current)
		if errors.Is(err, pgx.ErrNoRows) {
			return nil
		}
		if err != nil || !current || attempts >= maxResetGuesses {
			return err
		}
		if subtle.ConstantTimeCompare([]byte(stored), []byte(HashToken(code))) != 1 {
			_, err = tx.Exec(ctx, "UPDATE password_resets SET attempts = attempts + 1 WHERE user_id = $1", userID)
			return err
		}
		ok = true
		if _, err := tx.Exec(ctx, "DELETE FROM password_resets WHERE user_id = $1", userID); err != nil {
			return err
		}
		// The email is proven, so every household this person is in gets the new password.
		_, err = tx.Exec(ctx, "SELECT set_password_by_email($1, $2)", email, hash)
		return err
	})
	if err == nil && !ok {
		return ErrBadResetCode
	}
	return err
}

// SetMemberPassword lets an admin give a family member a new password.
func (s *Store) SetMemberPassword(ctx context.Context, householdID, userID, newPassword string) error {
	hash, err := HashPassword(newPassword)
	if err != nil {
		return err
	}
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		return replacePassword(ctx, tx, userID, hash)
	})
}

func replacePassword(ctx context.Context, tx pgx.Tx, userID, hash string) error {
	// id::text so a malformed id is "not found" rather than a query error.
	tag, err := tx.Exec(ctx, "UPDATE users SET password_hash = $2 WHERE id::text = $1", userID, hash)
	if err != nil {
		return err
	}
	if tag.RowsAffected() == 0 {
		return ErrNotFound
	}
	_, err = tx.Exec(ctx, "DELETE FROM sessions WHERE user_id::text = $1", userID)
	return err
}
