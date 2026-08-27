package google

import (
	"context"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

type Account struct {
	ID                    string
	HouseholdID           string
	EncryptedRefreshToken []byte
	Scope                 string
	LastPolledAt          int64
}

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

// SaveAccount upserts the encrypted refresh token for a household. One Google
// connection per household: a re-connect replaces the stored token.
func (s *Store) SaveAccount(ctx context.Context, householdID, userID string, encToken []byte, scope string) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		var userArg any
		if userID != "" {
			userArg = userID
		}
		_, err := tx.Exec(ctx, `
INSERT INTO google_accounts (id, household_id, user_id, encrypted_refresh_token, scope)
VALUES (gen_random_uuid(), $1, $2, $3, $4)
ON CONFLICT (household_id) DO UPDATE SET
    user_id = EXCLUDED.user_id,
    encrypted_refresh_token = EXCLUDED.encrypted_refresh_token,
    scope = EXCLUDED.scope`,
			householdID, userArg, encToken, scope)
		return err
	})
}

// ListAccounts returns every connected account across all households via a
// SECURITY DEFINER function that bypasses FORCE RLS. The poll worker is a server
// process, not a household-scoped request, so it sets no app.household_id.
func (s *Store) ListAccounts(ctx context.Context) ([]Account, error) {
	rows, err := s.pool.Query(ctx, "SELECT id, household_id, encrypted_refresh_token, scope, last_polled_at FROM google_accounts_list()")
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var out []Account
	for rows.Next() {
		var a Account
		if err := rows.Scan(&a.ID, &a.HouseholdID, &a.EncryptedRefreshToken, &a.Scope, &a.LastPolledAt); err != nil {
			return nil, err
		}
		out = append(out, a)
	}
	return out, rows.Err()
}

// MarkPolled compare-and-sets last_polled_at so two overlapping workers cannot
// both claim the same account. Returns true when this caller won the claim.
func (s *Store) MarkPolled(ctx context.Context, id string, seenLastPolled, now int64) (bool, error) {
	var n int
	err := s.pool.QueryRow(ctx, "SELECT google_account_mark_polled($1, $2, $3)", id, seenLastPolled, now).Scan(&n)
	if err != nil {
		return false, err
	}
	return n == 1, nil
}

// HasAccount reports whether a household has a connected Google account.
func (s *Store) HasAccount(ctx context.Context, householdID string) (bool, error) {
	var n int
	err := s.pool.QueryRow(ctx,
		"SELECT COUNT(*) FROM google_accounts WHERE household_id = $1",
		householdID).Scan(&n)
	return n > 0, err
}
