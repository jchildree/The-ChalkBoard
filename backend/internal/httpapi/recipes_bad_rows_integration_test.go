package httpapi

import (
	"testing"

	"github.com/chalkboard/api/internal/recipes"
)

// A row the server cannot store must not stop the rest of the batch.
func TestIntegrationRecipeSyncSkipsUnstorableRows(t *testing.T) {
	h := integrationServer(t)
	owner := signupToken(t, h, "Owner House")
	other := signupToken(t, h, "Other House")

	foreign := newUUID(t)
	postRecipesSync(t, h, owner, recipesSyncRequest{
		Mutations: []recipes.Recipe{{ID: foreign, Title: "Theirs", UpdatedTs: 100}},
	})

	mine := newUUID(t)
	resp := postRecipesSync(t, h, other, recipesSyncRequest{
		Mutations: []recipes.Recipe{
			{ID: "seed-avocado-toast", Title: "Sample", UpdatedTs: 200},
			{ID: foreign, Title: "Taken over", UpdatedTs: 200},
			{ID: mine, Title: "Mine", Steps: "Cook @rice{1%cup}.", UpdatedTs: 200},
		},
	})
	got, ok := findRecipe(resp.Recipes, mine)
	if !ok || got.Steps != "Cook rice." {
		t.Fatalf("good recipe must be saved and converted: ok=%v %+v", ok, got)
	}

	theirs := postRecipesSync(t, h, owner, recipesSyncRequest{})
	if kept, _ := findRecipe(theirs.Recipes, foreign); kept.Title != "Theirs" {
		t.Fatalf("another household's recipe changed: %q", kept.Title)
	}
}
