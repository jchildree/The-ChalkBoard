package auth

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
)

// HouseholdRef is one family a person belongs to.
type HouseholdRef struct {
	HouseholdID string
	Name        string
	UserID      string
	Role        string
}

// Households lists every family the signed-in person is in, current one included.
func (s *Store) Households(ctx context.Context, userID string) ([]HouseholdRef, error) {
	rows, err := s.pool.Query(ctx,
		"SELECT household_id, household_name, user_id, role FROM my_households($1)", userID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []HouseholdRef{}
	for rows.Next() {
		var h HouseholdRef
		if err := rows.Scan(&h.HouseholdID, &h.Name, &h.UserID, &h.Role); err != nil {
			return nil, err
		}
		out = append(out, h)
	}
	return out, rows.Err()
}

// JoinHousehold adds the signed-in person to the family behind an invite code and signs them
// in there. Errors match ErrInvite, plus a unique violation when they are already members.
func (s *Store) JoinHousehold(ctx context.Context, userID, code string) (Session, error) {
	var newUserID, householdID string
	err := s.pool.QueryRow(ctx,
		"SELECT user_id, household_id FROM join_household($1, $2)", userID, code,
	).Scan(&newUserID, &householdID)
	var pgErr *pgconn.PgError
	if errors.As(err, &pgErr) {
		return Session{}, errors.Join(ErrInvite, pgErr)
	}
	if err != nil {
		return Session{}, err
	}
	return s.createSession(ctx, householdID, newUserID)
}

// SwitchHousehold signs the person in to another of their families and ends the current session.
func (s *Store) SwitchHousehold(ctx context.Context, p Principal, token, targetHouseholdID string) (Session, error) {
	mine, err := s.Households(ctx, p.UserID)
	if err != nil {
		return Session{}, err
	}
	for _, h := range mine {
		if h.HouseholdID != targetHouseholdID {
			continue
		}
		sess, err := s.createSession(ctx, h.HouseholdID, h.UserID)
		if err != nil {
			return Session{}, err
		}
		if h.HouseholdID != p.HouseholdID {
			_ = s.Logout(ctx, p.HouseholdID, token)
		}
		return sess, nil
	}
	return Session{}, pgx.ErrNoRows
}
