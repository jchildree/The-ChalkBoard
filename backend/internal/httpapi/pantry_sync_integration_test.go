package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/pantry"
)

func findPantryItem(items []pantry.Item, id string) (pantry.Item, bool) {
	for _, d := range items {
		if d.ID == id {
			return d, true
		}
	}
	return pantry.Item{}, false
}

func postPantrySync(t *testing.T, h http.Handler, token string, req pantrySyncRequest) pantrySyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/pantry/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("pantry sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp pantrySyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode pantry sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationPantrySyncLWWDeleteAndIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Pantry House A")
	tokenB := signupToken(t, h, "Pantry House B")

	id := newUUID(t)
	first := postPantrySync(t, h, tokenA, pantrySyncRequest{
		Mutations: []pantry.Item{{ID: id, Name: "Butter", Category: "Dairy", Quantity: 2, UpdatedTs: 100}},
	})
	got, ok := findPantryItem(first.Items, id)
	if !ok || got.Name != "Butter" || got.Category != "Dairy" || got.Quantity != 2 {
		t.Fatalf("round trip mismatch: %+v", first.Items)
	}

	stale := postPantrySync(t, h, tokenA, pantrySyncRequest{
		Mutations: []pantry.Item{{ID: id, Name: "Old", Quantity: 9, UpdatedTs: 50}},
	})
	if got, ok = findPantryItem(stale.Items, id); !ok || got.Quantity != 2 {
		t.Fatalf("stale write overwrote a newer row: %+v", got)
	}

	del := postPantrySync(t, h, tokenA, pantrySyncRequest{
		Since:     first.Cursor,
		Mutations: []pantry.Item{{ID: id, Name: "Butter", Quantity: 2, UpdatedTs: 200, Deleted: true}},
	})
	if got, ok = findPantryItem(del.Items, id); !ok || !got.Deleted {
		t.Fatalf("tombstone not returned: %+v", del.Items)
	}

	respB := postPantrySync(t, h, tokenB, pantrySyncRequest{})
	if _, leaked := findPantryItem(respB.Items, id); leaked {
		t.Fatal("household B saw household A's pantry; RLS leak")
	}
}
