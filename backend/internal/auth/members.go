package auth

import (
	"context"
	"errors"
	"regexp"
	"strings"
	"time"

	"github.com/chalkboard/api/internal/db"
	"github.com/jackc/pgx/v5"
)

// KidSuffix marks users.email values that are really kid usernames.
const KidSuffix = "@kid.chalkboard"

var (
	ErrLastAdmin  = errors.New("household must keep at least one admin")
	ErrNotFound   = errors.New("not found")
	usernameRegex = regexp.MustCompile(`^[a-z0-9._-]{3,32}$`)
)

// Identifier turns what a person typed into the stored email value: anything
// without an "@" is a kid username. ok is false for an invalid username, or for
// an email that tries to use the kid suffix.
func Identifier(raw string) (stored string, ok bool) {
	raw = strings.TrimSpace(raw)
	if strings.Contains(raw, "@") {
		return raw, !strings.HasSuffix(strings.ToLower(raw), KidSuffix)
	}
	name := strings.ToLower(raw)
	if !usernameRegex.MatchString(name) {
		return "", false
	}
	return name + KidSuffix, true
}

// LoginName is the inverse of Identifier, for display.
func LoginName(stored string) string {
	return strings.TrimSuffix(stored, KidSuffix)
}

type Member struct {
	ID          string    `json:"id"`
	DisplayName string    `json:"display_name"`
	LoginName   string    `json:"login_name"`
	Role        string    `json:"role"`
	CreatedAt   time.Time `json:"created_at"`
}

type PendingInvite struct {
	ID        string    `json:"id"`
	Code      string    `json:"code"`
	Role      string    `json:"role"`
	ExpiresAt time.Time `json:"expires_at"`
}

func (s *Store) ListMembers(ctx context.Context, householdID string) ([]Member, error) {
	out := []Member{}
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		rows, err := tx.Query(ctx,
			"SELECT id, display_name, email, role, created_at FROM users ORDER BY created_at, id")
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			var m Member
			var stored string
			if err := rows.Scan(&m.ID, &m.DisplayName, &stored, &m.Role, &m.CreatedAt); err != nil {
				return err
			}
			m.LoginName = LoginName(stored)
			out = append(out, m)
		}
		return rows.Err()
	})
	return out, err
}

// lockAdminCount returns how many admins the household has, after locking the
// user rows so two concurrent demotions cannot both pass the check.
func lockAdminCount(ctx context.Context, tx pgx.Tx) (int, error) {
	rows, err := tx.Query(ctx, "SELECT role FROM users FOR UPDATE")
	if err != nil {
		return 0, err
	}
	defer rows.Close()
	n := 0
	for rows.Next() {
		var role string
		if err := rows.Scan(&role); err != nil {
			return 0, err
		}
		if role == "admin" {
			n++
		}
	}
	return n, rows.Err()
}

func (s *Store) SetMemberRole(ctx context.Context, householdID, userID, role string) error {
	if role != "admin" && role != "adult" && role != "kid" {
		return errors.New("invalid role")
	}
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		admins, err := lockAdminCount(ctx, tx)
		if err != nil {
			return err
		}
		var current string
		err = tx.QueryRow(ctx, "SELECT role FROM users WHERE id = $1", userID).Scan(&current)
		if errors.Is(err, pgx.ErrNoRows) {
			return ErrNotFound
		}
		if err != nil {
			return err
		}
		if current == "admin" && role != "admin" && admins <= 1 {
			return ErrLastAdmin
		}
		_, err = tx.Exec(ctx, "UPDATE users SET role = $2 WHERE id = $1", userID, role)
		return err
	})
}

// RemoveMember deletes the account; sessions go with it (ON DELETE CASCADE).
func (s *Store) RemoveMember(ctx context.Context, householdID, userID string) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		admins, err := lockAdminCount(ctx, tx)
		if err != nil {
			return err
		}
		var current string
		err = tx.QueryRow(ctx, "SELECT role FROM users WHERE id = $1", userID).Scan(&current)
		if errors.Is(err, pgx.ErrNoRows) {
			return ErrNotFound
		}
		if err != nil {
			return err
		}
		if current == "admin" && admins <= 1 {
			return ErrLastAdmin
		}
		return deleteUser(ctx, tx, userID)
	})
}

func (s *Store) ListInvites(ctx context.Context, householdID string) ([]PendingInvite, error) {
	out := []PendingInvite{}
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		rows, err := tx.Query(ctx,
			"SELECT id, code, role, expires_at FROM invites WHERE accepted_at IS NULL AND expires_at > now() ORDER BY created_at DESC")
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			var i PendingInvite
			if err := rows.Scan(&i.ID, &i.Code, &i.Role, &i.ExpiresAt); err != nil {
				return err
			}
			out = append(out, i)
		}
		return rows.Err()
	})
	return out, err
}

func (s *Store) RevokeInvite(ctx context.Context, householdID, inviteID string) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		tag, err := tx.Exec(ctx, "DELETE FROM invites WHERE id = $1 AND accepted_at IS NULL", inviteID)
		if err != nil {
			return err
		}
		if tag.RowsAffected() == 0 {
			return ErrNotFound
		}
		return nil
	})
}

func (s *Store) NameAndEmail(ctx context.Context, householdID, userID string) (name, email string, err error) {
	err = db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx, "SELECT display_name, email FROM users WHERE id = $1", userID).Scan(&name, &email)
	})
	return name, email, err
}

func (s *Store) DisplayName(ctx context.Context, householdID, userID string) (string, error) {
	var name string
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx, "SELECT display_name FROM users WHERE id = $1", userID).Scan(&name)
	})
	return name, err
}

// RenameHousehold changes the family's name. RLS limits the update to the caller's own family.
func (s *Store) RenameHousehold(ctx context.Context, householdID, name string) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		tag, err := tx.Exec(ctx, "UPDATE households SET name = $2 WHERE id = $1", householdID, name)
		if err != nil {
			return err
		}
		if tag.RowsAffected() == 0 {
			return ErrNotFound
		}
		return nil
	})
}

// SetMemberName changes the name shown for a member. RLS keeps it inside the caller's family.
func (s *Store) SetMemberName(ctx context.Context, householdID, userID, name string) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		tag, err := tx.Exec(ctx, "UPDATE users SET display_name = $2 WHERE id = $1", userID, name)
		if err != nil {
			return err
		}
		if tag.RowsAffected() == 0 {
			return ErrNotFound
		}
		return nil
	})
}
