package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/prefs"
)

func postAllergensSync(t *testing.T, h http.Handler, token string, req prefs.Allergens) prefs.Allergens {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/household/allergens/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("allergens sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp prefs.Allergens
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationAllergensSyncLWW(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Allergen House")

	first := postAllergensSync(t, h, token, prefs.Allergens{Allergens: "gluten\ndairy", UpdatedTs: 100})
	if first.Allergens != "gluten\ndairy" || first.UpdatedTs != 100 {
		t.Fatalf("first sync mismatch: %+v", first)
	}

	stale := postAllergensSync(t, h, token, prefs.Allergens{Allergens: "soy", UpdatedTs: 50})
	if stale.Allergens != "gluten\ndairy" || stale.UpdatedTs != 100 {
		t.Fatalf("stale write won; got %+v", stale)
	}

	newer := postAllergensSync(t, h, token, prefs.Allergens{Allergens: "egg", UpdatedTs: 200})
	if newer.Allergens != "egg" || newer.UpdatedTs != 200 {
		t.Fatalf("newer write lost; got %+v", newer)
	}
}

func TestIntegrationAllergensIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Allergen House A")
	tokenB := signupToken(t, h, "Allergen House B")

	postAllergensSync(t, h, tokenA, prefs.Allergens{Allergens: "peanut", UpdatedTs: 100})

	respB := postAllergensSync(t, h, tokenB, prefs.Allergens{Allergens: "", UpdatedTs: 0})
	if respB.Allergens == "peanut" {
		t.Fatal("household B saw household A's allergens; RLS leak")
	}
}
