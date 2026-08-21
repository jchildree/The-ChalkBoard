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
	conn.Close(ctx)

	if err := recipes.BackfillCookSource(ctx, url); err != nil {
		t.Fatalf("BackfillCookSource: %v", err)
	}

	resp := postRecipesSync(t, h, token, recipesSyncRequest{Since: 0})
	got, ok := findRecipe(resp.Recipes, recipeID)
	if !ok {
		t.Fatalf("recipe not returned; recipes=%+v", resp.Recipes)
	}
	if got.CookSource == "" {
		t.Fatal("backfill must repopulate cook_source on a preexisting empty row")
	}
	if got.Parsed == nil || len(got.Parsed.Ingredients) == 0 {
		t.Fatalf("backfilled recipe must parse to non-empty ingredients; parsed=%+v", got.Parsed)
	}
}
