package db

import (
	"context"
	"os"
	"testing"
)

func TestEveryHouseholdScopedTableHasForcedRLS(t *testing.T) {
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set; skipping integration test")
	}
	ctx := context.Background()
	pool, err := NewPool(ctx, url, "chalkboard_app")
	if err != nil {
		t.Fatalf("NewPool: %v", err)
	}
	defer pool.Close()

	const q = `
SELECT c.relname, c.relrowsecurity, c.relforcerowsecurity,
       EXISTS (SELECT 1 FROM pg_policies p
               WHERE p.schemaname = 'public' AND p.tablename = c.relname)
FROM pg_class c
JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public' AND c.relkind = 'r'
  AND EXISTS (SELECT 1 FROM information_schema.columns col
              WHERE col.table_schema = 'public'
                AND col.table_name = c.relname
                AND col.column_name = 'household_id')
ORDER BY c.relname`

	rows, err := pool.Query(ctx, q)
	if err != nil {
		t.Fatalf("catalog query: %v", err)
	}
	defer rows.Close()

	var checked int
	for rows.Next() {
		var name string
		var rls, force, hasPolicy bool
		if err := rows.Scan(&name, &rls, &force, &hasPolicy); err != nil {
			t.Fatalf("scan: %v", err)
		}
		checked++
		if !rls {
			t.Errorf("table %q has household_id but ROW LEVEL SECURITY is not enabled", name)
		}
		if !force {
			t.Errorf("table %q does not FORCE ROW LEVEL SECURITY; table owner would bypass isolation", name)
		}
		if !hasPolicy {
			t.Errorf("table %q has RLS enabled but no policy; all rows are denied", name)
		}
	}
	if err := rows.Err(); err != nil {
		t.Fatalf("rows: %v", err)
	}
	if checked == 0 {
		t.Fatal("no household-scoped tables found; migrations not applied to TEST_DATABASE_URL")
	}
}
