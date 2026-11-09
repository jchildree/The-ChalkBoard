package httpapi

import (
	"encoding/json"
	"net/http"
	"testing"

	"github.com/chalkboard/api/internal/recipes"
)

func TestIntegrationPublishRequiresEditsToBuiltin(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Builtin Publish House")
	if c, _, _ := do(t, h, http.MethodPost, "/v1/entitlement/verify", token,
		map[string]string{"plan": "plus", "purchase_token": "tok"}); c != http.StatusOK {
		t.Fatalf("verify = %d", c)
	}

	_, _, raw := do(t, h, http.MethodGet, "/v1/recipes/community?q=carbonara", token, nil)
	var list struct {
		Recipes []recipes.Recipe `json:"recipes"`
	}
	if err := json.Unmarshal([]byte(raw), &list); err != nil || len(list.Recipes) == 0 {
		t.Fatalf("library search = %s (err %v), want the carbonara seed", raw, err)
	}

	code, _, cloneRaw := do(t, h, http.MethodPost, "/v1/recipes/community/"+list.Recipes[0].ID+"/clone", token, nil)
	if code != http.StatusCreated {
		t.Fatalf("clone = %d, want 201", code)
	}
	var clone recipes.Recipe
	if err := json.Unmarshal([]byte(cloneRaw), &clone); err != nil {
		t.Fatalf("decode clone: %v", err)
	}

	publish := map[string]string{"recipe_id": clone.ID}
	if c, _, body := do(t, h, http.MethodPost, "/v1/recipes/community", token, publish); c != http.StatusConflict {
		t.Fatalf("publish unchanged built-in = %d, want 409; body=%s clone=%s", c, body, cloneRaw)
	}

	clone.Description += " Now with extra lime."
	clone.UpdatedTs++
	postRecipesSync(t, h, token, recipesSyncRequest{Mutations: []recipes.Recipe{clone}})
	if c, _, _ := do(t, h, http.MethodPost, "/v1/recipes/community", token, publish); c != http.StatusOK {
		t.Fatalf("publish edited copy = %d, want 200", c)
	}
}
