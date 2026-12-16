package auth

import (
	"context"
	"errors"
	"fmt"
	"log"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

const (
	sessionTTL = 30 * 24 * time.Hour
	// How stale a session's expiry may get before a request pushes it out again.
	sessionRenewAfter = 24 * time.Hour
	inviteTTL         = 7 * 24 * time.Hour
)

var (
	ErrInvalidCredentials = errors.New("invalid credentials")
	ErrInvalidSession     = errors.New("invalid session")
	ErrInvite             = errors.New("invite error")
)

type Session struct {
	Token       string
	UserID      string
	HouseholdID string
}

type Principal struct {
	UserID      string
	HouseholdID string
	Role        string
}

type Invite struct {
	ID   string
	Code string
}

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

func (s *Store) Signup(ctx context.Context, householdName, email, displayName, password string) (Session, error) {
	hash, err := HashPassword(password)
	if err != nil {
		return Session{}, err
	}

	var householdID, userID string
	err = s.pool.QueryRow(ctx,
		"SELECT household_id, user_id FROM signup_household($1, $2, $3, $4)",
		householdName, email, displayName, hash,
	).Scan(&householdID, &userID)
	if err != nil {
		return Session{}, err
	}

	return s.createSession(ctx, householdID, userID)
}

func (s *Store) Login(ctx context.Context, email, password string) (Session, error) {
	rows, err := s.pool.Query(ctx,
		"SELECT user_id, household_id, password_hash FROM login_lookup($1)",
		email,
	)
	if err != nil {
		return Session{}, err
	}
	defer rows.Close()

	// One row per household the person belongs to, most recently used first. Linked rows share
	// a hash, so each distinct hash is checked once.
	tried := map[string]bool{}
	found := false
	for rows.Next() {
		var userID, householdID string
		var passwordHash *string
		if err := rows.Scan(&userID, &householdID, &passwordHash); err != nil {
			return Session{}, err
		}
		found = true
		if passwordHash == nil || tried[*passwordHash] {
			continue
		}
		tried[*passwordHash] = true
		if CheckPassword(*passwordHash, password) {
			rows.Close()
			return s.createSession(ctx, householdID, userID)
		}
	}
	if err := rows.Err(); err != nil {
		return Session{}, err
	}
	if !found || len(tried) == 0 {
		CheckDummyPassword(password)
	}
	return Session{}, ErrInvalidCredentials
}

func (s *Store) Authenticate(ctx context.Context, plaintextToken string) (Principal, error) {
	var userID, householdID, role string
	var expiresAt time.Time
	err := s.pool.QueryRow(ctx,
		"SELECT user_id, household_id, expires_at, role FROM session_lookup($1)",
		HashToken(plaintextToken),
	).Scan(&userID, &householdID, &expiresAt, &role)
	if errors.Is(err, pgx.ErrNoRows) {
		return Principal{}, ErrInvalidSession
	}
	if err != nil {
		return Principal{}, err
	}

	if !expiresAt.After(time.Now()) {
		return Principal{}, ErrInvalidSession
	}

	// A session in use stays alive; only one left idle for sessionTTL ends. Writing at most
	// once a day keeps most requests read-only.
	if time.Until(expiresAt) < sessionTTL-sessionRenewAfter {
		err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
			_, err := tx.Exec(ctx, "UPDATE sessions SET expires_at = $2 WHERE token_hash = $1",
				HashToken(plaintextToken), time.Now().Add(sessionTTL))
			return err
		})
		if err != nil {
			// The session is still valid; the next request tries again.
			log.Printf("renew session: %v", err)
		}
	}

	return Principal{UserID: userID, HouseholdID: householdID, Role: role}, nil
}

func (s *Store) Logout(ctx context.Context, householdID, plaintextToken string) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		_, err := tx.Exec(ctx, "DELETE FROM sessions WHERE token_hash = $1", HashToken(plaintextToken))
		return err
	})
}

func (s *Store) CreateInvite(ctx context.Context, householdID, email, role string) (Invite, error) {
	if role != "adult" && role != "kid" {
		return Invite{}, fmt.Errorf("invalid role: %q", role)
	}

	code, err := newInviteCode()
	if err != nil {
		return Invite{}, err
	}

	var emailArg any
	if email != "" {
		emailArg = email
	}

	var id string
	err = db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx,
			"INSERT INTO invites (household_id, code, email, role, expires_at) VALUES ($1, $2, $3, $4, $5) RETURNING id",
			householdID, code, emailArg, role, time.Now().Add(inviteTTL),
		).Scan(&id)
	})
	if err != nil {
		return Invite{}, err
	}

	return Invite{ID: id, Code: code}, nil
}

func (s *Store) AcceptInvite(ctx context.Context, code, email, displayName, password string) (Session, error) {
	hash, err := HashPassword(password)
	if err != nil {
		return Session{}, err
	}

	var userID, householdID string
	err = s.pool.QueryRow(ctx,
		"SELECT user_id, household_id FROM accept_invite($1, $2, $3, $4)",
		code, email, displayName, hash,
	).Scan(&userID, &householdID)
	var pgErr *pgconn.PgError
	if errors.As(err, &pgErr) {
		// Join so the result satisfies errors.Is(err, ErrInvite) AND still
		// exposes the original *pgconn.PgError (with its SQLSTATE) via
		// errors.As, letting callers distinguish a 23505 unique violation
		// from a RAISE'd invalid/used/expired invite (P0001).
		return Session{}, errors.Join(ErrInvite, pgErr)
	}
	if err != nil {
		return Session{}, err
	}

	return s.createSession(ctx, householdID, userID)
}

func (s *Store) createSession(ctx context.Context, householdID, userID string) (Session, error) {
	plaintext, tokenHash, err := NewSessionToken()
	if err != nil {
		return Session{}, err
	}

	err = db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		_, err := tx.Exec(ctx,
			"INSERT INTO sessions (token_hash, user_id, household_id, expires_at) VALUES ($1, $2, $3, $4)",
			tokenHash, userID, householdID, time.Now().Add(sessionTTL),
		)
		return err
	})
	if err != nil {
		return Session{}, err
	}

	return Session{Token: plaintext, UserID: userID, HouseholdID: householdID}, nil
}
