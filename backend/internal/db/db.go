package db

import (
	"context"
	"fmt"
	"regexp"
	"strings"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
)

var roleNamePattern = regexp.MustCompile(`^[a-zA-Z_][a-zA-Z0-9_]*$`)

// ValidRoleName reports whether name is a safe SQL identifier for SET ROLE.
// A role name cannot be a bound parameter, so it must be validated and quoted.
func ValidRoleName(name string) bool {
	return roleNamePattern.MatchString(name)
}

func quoteIdent(ident string) string {
	return `"` + strings.ReplaceAll(ident, `"`, `""`) + `"`
}

// NewPool builds a pool that runs SET ROLE appRole on every new connection so
// forced RLS applies (the owner would otherwise bypass it).
func NewPool(ctx context.Context, databaseURL, appRole string) (*pgxpool.Pool, error) {
	if !ValidRoleName(appRole) {
		return nil, fmt.Errorf("invalid app role name: %q", appRole)
	}

	cfg, err := pgxpool.ParseConfig(databaseURL)
	if err != nil {
		return nil, err
	}

	setRole := "SET ROLE " + quoteIdent(appRole)
	cfg.AfterConnect = func(ctx context.Context, conn *pgx.Conn) error {
		_, err := conn.Exec(ctx, setRole)
		return err
	}

	return pgxpool.NewWithConfig(ctx, cfg)
}

// WithHousehold runs fn inside a tx that has app.household_id set for RLS.
// SET LOCAL cannot take a bind param, so set_config is used to pass the uuid
// as a bound value.
func WithHousehold(ctx context.Context, pool *pgxpool.Pool, householdID string, fn func(pgx.Tx) error) error {
	tx, err := pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx)

	if _, err := tx.Exec(ctx, "SELECT set_config('app.household_id', $1, true)", householdID); err != nil {
		return err
	}

	if err := fn(tx); err != nil {
		return err
	}

	return tx.Commit(ctx)
}
