package httpapi

import (
	"encoding/json"
	"net/http"
	"testing"

	"github.com/chalkboard/api/internal/mealplan"
	"github.com/chalkboard/api/internal/shoplist"
)

func syncShopList(t *testing.T, h http.Handler, token string, req shopListSyncRequest) shopListSyncResponse {
	t.Helper()
	code, _, raw := do(t, h, http.MethodPost, "/v1/shopping/list/sync", token, req)
	if code != http.StatusOK {
		t.Fatalf("shop list sync status = %d, want 200; body=%s", code, raw)
	}
	var resp shopListSyncResponse
	if err := json.Unmarshal([]byte(raw), &resp); err != nil {
		t.Fatalf("decode: %v; body=%s", err, raw)
	}
	return resp
}

func TestIntegrationShopListSync(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "List House")
	id := newUUID(t)

	first := syncShopList(t, h, token, shopListSyncRequest{
		Mutations: []shoplist.Item{{ID: id, Name: "milk", Quantity: "2 L", Aisle: "Dairy", UpdatedTs: 100}},
	})
	if len(first.Items) != 1 || first.Items[0].Name != "milk" || first.Items[0].Checked {
		t.Fatalf("after add: %+v", first.Items)
	}

	// An item added without an aisle gets sorted; a chosen aisle is kept.
	auto := newUUID(t)
	kept := newUUID(t)
	sorted := syncShopList(t, h, token, shopListSyncRequest{
		Since: first.Cursor,
		Mutations: []shoplist.Item{
			{ID: auto, Name: "sour cream", UpdatedTs: 100},
			{ID: kept, Name: "cumin", Aisle: "My Shelf", UpdatedTs: 100},
		},
	})
	aisles := map[string]string{}
	for _, it := range sorted.Items {
		aisles[it.Name] = it.Aisle
	}
	if aisles["sour cream"] != "Dairy" || aisles["cumin"] != "My Shelf" {
		t.Fatalf("aisles = %+v", aisles)
	}
	first.Cursor = sorted.Cursor

	// Older write loses.
	stale := syncShopList(t, h, token, shopListSyncRequest{
		Since:     first.Cursor,
		Mutations: []shoplist.Item{{ID: id, Name: "stale", UpdatedTs: 50}},
	})
	if len(stale.Items) != 0 {
		t.Fatalf("stale write returned rows: %+v", stale.Items)
	}

	// Check off, then delete.
	checked := syncShopList(t, h, token, shopListSyncRequest{
		Since:     first.Cursor,
		Mutations: []shoplist.Item{{ID: id, Name: "milk", Quantity: "2 L", Aisle: "Dairy", Checked: true, UpdatedTs: 200}},
	})
	if len(checked.Items) != 1 || !checked.Items[0].Checked {
		t.Fatalf("after check: %+v", checked.Items)
	}
	removed := syncShopList(t, h, token, shopListSyncRequest{
		Since:     checked.Cursor,
		Mutations: []shoplist.Item{{ID: id, Name: "milk", Deleted: true, UpdatedTs: 300}},
	})
	if len(removed.Items) != 1 || !removed.Items[0].Deleted {
		t.Fatalf("after delete: %+v", removed.Items)
	}

	// Another household sees nothing.
	other := signupToken(t, h, "Other List House")
	if got := syncShopList(t, h, other, shopListSyncRequest{}); len(got.Items) != 0 {
		t.Fatalf("cross-household leak: %+v", got.Items)
	}
}

func TestIntegrationShopListRejectsBlankName(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Blank House")
	code, _, _ := do(t, h, http.MethodPost, "/v1/shopping/list/sync", token, shopListSyncRequest{
		Mutations: []shoplist.Item{{ID: newUUID(t), UpdatedTs: 1}},
	})
	if code != http.StatusBadRequest {
		t.Fatalf("status = %d, want 400", code)
	}
}

func TestIntegrationMealPlanSyncAcceptsSeedRecipeID(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Seed Plan House")
	entry := mealplan.Entry{
		ID: newUUID(t), RecipeID: "seed-beef-tacos", PlannedDate: "2026-08-26",
		MealType: "dinner", Servings: 4, UpdatedTs: 10,
	}
	code, _, raw := do(t, h, http.MethodPost, "/v1/meal-plan/sync", token, mealPlanSyncRequest{
		Mutations: []mealplan.Entry{entry},
	})
	if code != http.StatusOK {
		t.Fatalf("meal-plan sync status = %d, want 200; body=%s", code, raw)
	}
	var resp mealPlanSyncResponse
	if err := json.Unmarshal([]byte(raw), &resp); err != nil {
		t.Fatalf("decode: %v", err)
	}
	if len(resp.Entries) != 1 || resp.Entries[0].RecipeID != "seed-beef-tacos" {
		t.Fatalf("entries = %+v", resp.Entries)
	}
}

func TestIntegrationLearnAisle(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Learn House")

	code, _, raw := do(t, h, http.MethodPost, "/v1/shopping/aisles/learn", token,
		learnAisleRequest{Name: "Sour Cream", Aisle: "Snacks"})
	if code != http.StatusOK {
		t.Fatalf("learn status = %d; body=%s", code, raw)
	}

	// The next unsorted item with that name follows the learned aisle.
	got := syncShopList(t, h, token, shopListSyncRequest{
		Mutations: []shoplist.Item{{ID: newUUID(t), Name: "sour cream", UpdatedTs: 1}},
	})
	if len(got.Items) != 1 || got.Items[0].Aisle != "Snacks" {
		t.Fatalf("learned aisle not applied: %+v", got.Items)
	}

	for _, bad := range []learnAisleRequest{
		{Name: "", Aisle: "Snacks"},
		{Name: "x", Aisle: ""},
		{Name: "a\nb", Aisle: "Snacks"},
		{Name: "x", Aisle: "[Evil]"},
	} {
		if code, _, _ := do(t, h, http.MethodPost, "/v1/shopping/aisles/learn", token, bad); code != http.StatusBadRequest {
			t.Fatalf("%+v: status = %d, want 400", bad, code)
		}
	}
}
