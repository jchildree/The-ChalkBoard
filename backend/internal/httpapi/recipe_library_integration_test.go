package httpapi

import (
	"encoding/json"
	"net/http"
	"strings"
	"testing"

	"github.com/chalkboard/api/internal/recipes"
	"github.com/google/uuid"
)

func TestIntegrationRecipeImageRoundTripAndGuards(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Image House")
	id := uuid.New().String()
	mut := func(img string, ts int64) recipesSyncRequest {
		return recipesSyncRequest{Mutations: []recipes.Recipe{{ID: id, Title: "Photo Pie", UpdatedTs: ts, ImageURL: img}}}
	}

	got, _ := findRecipe(postRecipesSync(t, h, token, mut("https://example.com/pie.webp", 1)).Recipes, id)
	if got.ImageURL != "https://example.com/pie.webp" {
		t.Fatalf("image_url = %q, want the https url", got.ImageURL)
	}
	got, _ = findRecipe(postRecipesSync(t, h, token, mut("javascript:alert(1)", 2)).Recipes, id)
	if got.ImageURL != "https://example.com/pie.webp" {
		t.Fatalf("bad scheme replaced image_url with %q", got.ImageURL)
	}
	got, _ = findRecipe(postRecipesSync(t, h, token, mut("data:image/jpeg;base64,/9j/4AAQ", 3)).Recipes, id)
	if !strings.HasPrefix(got.ImageURL, "data:image/jpeg") {
		t.Fatalf("data uri rejected: %q", got.ImageURL)
	}
	got, _ = findRecipe(postRecipesSync(t, h, token, mut("data:image/jpeg;base64,"+strings.Repeat("A", 500_000), 4)).Recipes, id)
	if !strings.HasPrefix(got.ImageURL, "data:image/jpeg;base64,/9j") {
		t.Fatalf("oversize image replaced stored value: len %d", len(got.ImageURL))
	}
	got, _ = findRecipe(postRecipesSync(t, h, token, mut("", 5)).Recipes, id)
	if got.ImageURL != "" {
		t.Fatalf("clearing image failed: %q", got.ImageURL)
	}
}

func TestIntegrationLibraryBrowseCloneAndDedup(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Library House")
	if c, _, _ := do(t, h, http.MethodPost, "/v1/entitlement/verify", token,
		map[string]string{"plan": "plus", "purchase_token": "tok"}); c != http.StatusOK {
		t.Fatalf("verify = %d", c)
	}

	// Library rows never ride the sync feed.
	for _, rc := range postRecipesSync(t, h, token, recipesSyncRequest{Since: 0}).Recipes {
		if rc.IsCommunity && strings.Contains(rc.CookSource, "nicholaswilde") && rc.Title == "Baked Black Bean Taquitos" {
			t.Fatalf("library recipe %q leaked into sync", rc.Title)
		}
	}

	_, _, raw := do(t, h, http.MethodGet, "/v1/recipes/community?q=Baked+Black+Bean+Taquitos", token, nil)
	var list struct {
		Recipes []recipes.Recipe `json:"recipes"`
	}
	if err := json.Unmarshal([]byte(raw), &list); err != nil || len(list.Recipes) == 0 {
		t.Fatalf("library search = %s (err %v), want the taquitos", raw, err)
	}
	src := list.Recipes[0]
	if !strings.HasPrefix(src.ImageURL, "https://nicholaswilde.io/recipes/assets/images/") {
		t.Fatalf("library image_url = %q, want the website image", src.ImageURL)
	}

	if c, _, _ := do(t, h, http.MethodPost, "/v1/recipes/community/"+src.ID+"/clone", token, nil); c != http.StatusCreated {
		t.Fatalf("first clone = %d, want 201", c)
	}
	if c, _, _ := do(t, h, http.MethodPost, "/v1/recipes/community/"+src.ID+"/clone", token, nil); c != http.StatusConflict {
		t.Fatalf("second clone = %d, want 409 duplicate", c)
	}
	if c, _, _ := do(t, h, http.MethodPost, "/v1/recipes/community/"+src.ID+"/clone?force=true", token, nil); c != http.StatusCreated {
		t.Fatalf("forced clone = %d, want 201", c)
	}
}
