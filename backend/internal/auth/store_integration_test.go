package auth

import (
	"context"
	"errors"
	"os"
	"testing"
	"time"

	"github.com/jackc/pgx/v5"

	"github.com/chalkboard/api/internal/db"
)

func integrationPool(t *testing.T) *Store {
	t.Helper()
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set; skipping integration test")
	}
	if err := db.Migrate(context.Background(), url); err != nil {
		t.Fatalf("Migrate: %v", err)
	}
	pool, err := db.NewPool(context.Background(), url, "chalkboard_app")
	if err != nil {
		t.Fatalf("NewPool: %v", err)
	}
	t.Cleanup(pool.Close)
	return NewStore(pool)
}

func uniqueEmail(prefix string) string {
	p, _, _ := NewSessionToken()
	return prefix + "-" + p[:12] + "@example.test"
}

func TestSignupThenAuthenticate(t *testing.T) {
	store := integrationPool(t)
	ctx := context.Background()

	email := uniqueEmail("signup")
	sess, err := store.Signup(ctx, "House A", email, "Alice", "hunter2hunter2")
	if err != nil {
		t.Fatalf("Signup: %v", err)
	}

	p, err := store.Authenticate(ctx, sess.Token)
	if err != nil {
		t.Fatalf("Authenticate: %v", err)
	}
	if p.HouseholdID != sess.HouseholdID {
		t.Fatalf("household mismatch: got %s want %s", p.HouseholdID, sess.HouseholdID)
	}
	if p.UserID != sess.UserID {
		t.Fatalf("user mismatch: got %s want %s", p.UserID, sess.UserID)
	}
	if p.Role != "admin" {
		t.Fatalf("household creator role: got %q want admin", p.Role)
	}
}

func TestLoginWrongPassword(t *testing.T) {
	store := integrationPool(t)
	ctx := context.Background()

	email := uniqueEmail("wrongpw")
	if _, err := store.Signup(ctx, "House B", email, "Bob", "correctpassword1"); err != nil {
		t.Fatalf("Signup: %v", err)
	}

	if _, err := store.Login(ctx, email, "notthepassword"); !errors.Is(err, ErrInvalidCredentials) {
		t.Fatalf("Login wrong password: got %v, want ErrInvalidCredentials", err)
	}

	sess, err := store.Login(ctx, email, "correctpassword1")
	if err != nil {
		t.Fatalf("Login correct password: %v", err)
	}
	if sess.Token == "" {
		t.Fatal("expected a session token")
	}
}

func TestLoginNullPasswordRejected(t *testing.T) {
	store := integrationPool(t)
	ctx := context.Background()

	email := uniqueEmail("nullpw")

	var householdID, userID string
	err := store.pool.QueryRow(ctx,
		"SELECT household_id, user_id FROM signup_household($1, $2, $3, $4)",
		"House C", email, "Carol", "seed",
	).Scan(&householdID, &userID)
	if err != nil {
		t.Fatalf("seed signup: %v", err)
	}

	err = db.WithHousehold(ctx, store.pool, householdID, func(tx pgx.Tx) error {
		_, err := tx.Exec(ctx, "UPDATE users SET password_hash = NULL WHERE id = $1", userID)
		return err
	})
	if err != nil {
		t.Fatalf("null out password: %v", err)
	}

	if _, err := store.Login(ctx, email, "anything"); !errors.Is(err, ErrInvalidCredentials) {
		t.Fatalf("Login with NULL hash: got %v, want ErrInvalidCredentials", err)
	}
}

func TestCrossHouseholdIsolation(t *testing.T) {
	store := integrationPool(t)
	ctx := context.Background()

	sessA, err := store.Signup(ctx, "House A", uniqueEmail("isoA"), "Alice", "passwordpassword")
	if err != nil {
		t.Fatalf("Signup A: %v", err)
	}
	sessB, err := store.Signup(ctx, "House B", uniqueEmail("isoB"), "Bob", "passwordpassword")
	if err != nil {
		t.Fatalf("Signup B: %v", err)
	}

	var count int
	err = db.WithHousehold(ctx, store.pool, sessA.HouseholdID, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx, "SELECT count(*) FROM users WHERE id = $1", sessB.UserID).Scan(&count)
	})
	if err != nil {
		t.Fatalf("cross-household query: %v", err)
	}
	if count != 0 {
		t.Fatalf("household A saw %d of household B's users; RLS leak", count)
	}
}

func TestAuthenticateRenewsSessionInUse(t *testing.T) {
	store := integrationPool(t)
	ctx := context.Background()

	sess, err := store.Signup(ctx, "House R", uniqueEmail("renew"), "Rae", "hunter2hunter2")
	if err != nil {
		t.Fatalf("Signup: %v", err)
	}
	setExpiry := func(in time.Duration) {
		t.Helper()
		err := db.WithHousehold(ctx, store.pool, sess.HouseholdID, func(tx pgx.Tx) error {
			_, err := tx.Exec(ctx, "UPDATE sessions SET expires_at = $2 WHERE token_hash = $1",
				HashToken(sess.Token), time.Now().Add(in))
			return err
		})
		if err != nil {
			t.Fatalf("set expiry: %v", err)
		}
	}
	expiry := func() (at time.Time) {
		t.Helper()
		err := store.pool.QueryRow(ctx, "SELECT expires_at FROM session_lookup($1)", HashToken(sess.Token)).Scan(&at)
		if err != nil {
			t.Fatalf("lookup: %v", err)
		}
		return at
	}

	setExpiry(time.Hour)
	if _, err := store.Authenticate(ctx, sess.Token); err != nil {
		t.Fatalf("Authenticate: %v", err)
	}
	if left := time.Until(expiry()); left < sessionTTL-time.Minute {
		t.Fatalf("expiry not renewed: %s left", left)
	}

	setExpiry(-time.Hour)
	if _, err := store.Authenticate(ctx, sess.Token); !errors.Is(err, ErrInvalidSession) {
		t.Fatalf("expired session: got %v want ErrInvalidSession", err)
	}
}
