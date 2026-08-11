package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/recipes"
)

func findRecipe(items []recipes.Recipe, id string) (recipes.Recipe, bool) {
	for _, rc := range items {
		if rc.ID == id {
			return rc, true
		}
	}
	return recipes.Recipe{}, false
}

func postRecipesSync(t *testing.T, h http.Handler, token string, req recipesSyncRequest) recipesSyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/recipes/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("recipes sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp recipesSyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode recipes sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationRecipesSyncPushPull(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Recipe House")

	recipeID := newUUID(t)

	resp := postRecipesSync(t, h, token, recipesSyncRequest{
		Since: 0,
		Mutations: []recipes.Recipe{{
			ID: recipeID, Title: "Chili", Description: "hearty",
			Minutes: 45, Cuisine: "Tex-Mex", Protein: "beef",
			Ingredients: "beans\ntomato", Allergens: "none",
			UpdatedTs: 100,
		}},
	})

	got, ok := findRecipe(resp.Recipes, recipeID)
	if !ok {
		t.Fatalf("pushed recipe not returned; recipes=%+v", resp.Recipes)
	}
	if got.Title != "Chili" || got.Cuisine != "Tex-Mex" || got.Protein != "beef" {
		t.Fatalf("recipe roundtrip mismatch: %+v", got)
	}
	if got.Ingredients != "beans\ntomato" || got.Allergens != "none" || got.Minutes != 45 {
		t.Fatalf("recipe field roundtrip mismatch: %+v", got)
	}
	if got.RowVersion == 0 {
		t.Fatal("server must assign nonzero row_version to every recipe")
	}
	if resp.Cursor != got.RowVersion {
		t.Fatalf("cursor = %d, want max row_version %d", resp.Cursor, got.RowVersion)
	}
	cursor := resp.Cursor

	replay := postRecipesSync(t, h, token, recipesSyncRequest{
		Since: cursor,
		Mutations: []recipes.Recipe{{
			ID: recipeID, Title: "Chili", Description: "hearty",
			Minutes: 45, Cuisine: "Tex-Mex", Protein: "beef",
			Ingredients: "beans\ntomato", Allergens: "none",
			UpdatedTs: 100,
		}},
	})
	if len(replay.Recipes) != 0 {
		t.Fatalf("idempotent replay changed nothing yet returned rows: %+v", replay)
	}
	if replay.Cursor != cursor {
		t.Fatalf("idempotent replay advanced cursor: %d -> %d", cursor, replay.Cursor)
	}
}

func TestIntegrationRecipesIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Recipe House A")
	tokenB := signupToken(t, h, "Recipe House B")

	recipeID := newUUID(t)
	postRecipesSync(t, h, tokenA, recipesSyncRequest{
		Since: 0,
		Mutations: []recipes.Recipe{{
			ID: recipeID, Title: "Private", UpdatedTs: 100,
		}},
	})

	respB := postRecipesSync(t, h, tokenB, recipesSyncRequest{Since: 0})
	if _, leaked := findRecipe(respB.Recipes, recipeID); leaked {
		t.Fatal("household B saw household A's recipe; RLS leak")
	}
}
