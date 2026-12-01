package httpapi

import (
	"context"
	"os"
	"testing"

	"github.com/jackc/pgx/v5"

	"github.com/chalkboard/api/internal/recipes"
)

func TestIntegrationBackfillCookSourceFillsPreexistingRows(t *testing.T) {
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set; skipping integration test")
	}

	h := integrationServer(t)
	token := signupToken(t, h, "Backfill House")

	recipeID := newUUID(t)
	postRecipesSync(t, h, token, recipesSyncRequest{
		Since: 0,
		Mutations: []recipes.Recipe{{
			ID: recipeID, Title: "Legacy Broth",
			Ingredients: "2 cup broth\nsalt", UpdatedTs: 100,
		}},
	})

	ctx := context.Background()
	conn, err := pgx.Connect(ctx, url)
	if err != nil {
		t.Fatalf("owner connect: %v", err)
	}
	tag, err := conn.Exec(ctx, "UPDATE recipes SET cook_source = '' WHERE id = $1", recipeID)
	if err != nil {
		conn.Close(ctx)
		t.Fatalf("blank cook_source: %v", err)
	}
	if tag.RowsAffected() != 1 {
		conn.Close(ctx)
		t.Fatalf("expected 1 row blanked, got %d", tag.RowsAffected())
	}
	defer conn.Close(ctx)

	if err := recipes.BackfillCookSource(ctx, url); err != nil {
		t.Fatalf("BackfillCookSource: %v", err)
	}

	var source string
	if err := conn.QueryRow(ctx, "SELECT cook_source FROM recipes WHERE id = $1", recipeID).Scan(&source); err != nil {
		t.Fatalf("read cook_source: %v", err)
	}
	if source == "" {
		t.Fatal("backfill must repopulate cook_source on a preexisting empty row")
	}
}
