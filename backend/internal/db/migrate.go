package db

import (
	"context"
	"fmt"
	"sort"
	"strings"

	"github.com/jackc/pgx/v5"

	migrations "github.com/chalkboard/api/db"
)

// Migrate applies pending SQL migrations tracked in schema_migrations. It uses a
// direct owner connection (not the app pool, which does SET ROLE to a non-owner
// role that cannot create roles or own objects).
//
// An existing database initialized via docker-entrypoint-initdb.d has the
// schema but no schema_migrations rows; Migrate baselines it by recording the
// embedded versions as already applied rather than re-running them.
func Migrate(ctx context.Context, databaseURL string) error {
	conn, err := pgx.Connect(ctx, databaseURL)
	if err != nil {
		return err
	}
	defer conn.Close(ctx)

	if _, err := conn.Exec(ctx, `CREATE TABLE IF NOT EXISTS schema_migrations (
		version    text PRIMARY KEY,
		applied_at timestamptz NOT NULL DEFAULT now()
	)`); err != nil {
		return err
	}

	files, err := migrationFiles()
	if err != nil {
		return err
	}

	applied, err := appliedVersions(ctx, conn)
	if err != nil {
		return err
	}

	if len(applied) == 0 {
		var existing *string
		if err := conn.QueryRow(ctx, "SELECT to_regclass('public.households')::text").Scan(&existing); err != nil {
			return err
		}
		if existing != nil {
			for _, f := range files {
				if _, err := conn.Exec(ctx, "INSERT INTO schema_migrations (version) VALUES ($1) ON CONFLICT DO NOTHING", f); err != nil {
					return err
				}
				applied[f] = struct{}{}
			}
		}
	}

	for _, f := range files {
		if _, ok := applied[f]; ok {
			continue
		}
		sqlBytes, err := migrations.FS.ReadFile("migrations/" + f)
		if err != nil {
			return err
		}
		if err := applyOne(ctx, conn, f, string(sqlBytes)); err != nil {
			return fmt.Errorf("migration %s: %w", f, err)
		}
	}

	return nil
}

func applyOne(ctx context.Context, conn *pgx.Conn, version, sql string) error {
	tx, err := conn.Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx)

	if _, err := tx.Exec(ctx, sql); err != nil {
		return err
	}
	if _, err := tx.Exec(ctx, "INSERT INTO schema_migrations (version) VALUES ($1)", version); err != nil {
		return err
	}
	return tx.Commit(ctx)
}

func migrationFiles() ([]string, error) {
	entries, err := migrations.FS.ReadDir("migrations")
	if err != nil {
		return nil, err
	}
	var names []string
	for _, e := range entries {
		if !e.IsDir() && strings.HasSuffix(e.Name(), ".sql") {
			names = append(names, e.Name())
		}
	}
	sort.Strings(names)
	return names, nil
}

func appliedVersions(ctx context.Context, conn *pgx.Conn) (map[string]struct{}, error) {
	rows, err := conn.Query(ctx, "SELECT version FROM schema_migrations")
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	applied := map[string]struct{}{}
	for rows.Next() {
		var v string
		if err := rows.Scan(&v); err != nil {
			return nil, err
		}
		applied[v] = struct{}{}
	}
	return applied, rows.Err()
}
