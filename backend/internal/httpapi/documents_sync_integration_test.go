package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/documents"
)

func findDocument(items []documents.Document, id string) (documents.Document, bool) {
	for _, d := range items {
		if d.ID == id {
			return d, true
		}
	}
	return documents.Document{}, false
}

func postDocumentsSync(t *testing.T, h http.Handler, token string, req documentsSyncRequest) documentsSyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/documents/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("documents sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp documentsSyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode documents sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationDocumentsSyncRoundTripAndLWW(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Document House")

	id := newUUID(t)
	resp := postDocumentsSync(t, h, token, documentsSyncRequest{
		Since: 0,
		Mutations: []documents.Document{{
			ID: id, Kind: "document", Status: "draft", Title: "Warranty", CapturedAt: 50, UpdatedTs: 100,
		}},
	})
	got, ok := findDocument(resp.Documents, id)
	if !ok {
		t.Fatalf("pushed document not returned: %+v", resp.Documents)
	}
	if got.Title != "Warranty" || got.Kind != "document" || got.Status != "draft" || got.CapturedAt != 50 {
		t.Fatalf("round trip mismatch: %+v", got)
	}
	if got.RowVersion == 0 || resp.Cursor != got.RowVersion {
		t.Fatalf("row_version/cursor mismatch: rv=%d cursor=%d", got.RowVersion, resp.Cursor)
	}

	confirmed := postDocumentsSync(t, h, token, documentsSyncRequest{
		Since: resp.Cursor,
		Mutations: []documents.Document{{
			ID: id, Kind: "document", Status: "confirmed", Title: "Warranty", CapturedAt: 50, UpdatedTs: 200,
		}},
	})
	if got, ok = findDocument(confirmed.Documents, id); !ok || got.Status != "confirmed" {
		t.Fatalf("newer write did not apply: %+v", confirmed.Documents)
	}

	stale := postDocumentsSync(t, h, token, documentsSyncRequest{
		Since: 0,
		Mutations: []documents.Document{{
			ID: id, Kind: "document", Status: "draft", Title: "Old title", CapturedAt: 50, UpdatedTs: 150,
		}},
	})
	if got, ok = findDocument(stale.Documents, id); !ok || got.Status != "confirmed" || got.Title != "Warranty" {
		t.Fatalf("stale write overwrote a newer row: %+v", got)
	}
}

func TestIntegrationDocumentsSoftDelete(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Document Delete House")

	id := newUUID(t)
	first := postDocumentsSync(t, h, token, documentsSyncRequest{
		Mutations: []documents.Document{{ID: id, Kind: "receipt", Status: "confirmed", Title: "Groceries", UpdatedTs: 10}},
	})
	del := postDocumentsSync(t, h, token, documentsSyncRequest{
		Since:     first.Cursor,
		Mutations: []documents.Document{{ID: id, Kind: "receipt", Status: "confirmed", Title: "Groceries", UpdatedTs: 20, Deleted: true}},
	})
	if got, ok := findDocument(del.Documents, id); !ok || !got.Deleted {
		t.Fatalf("tombstone not returned: %+v", del.Documents)
	}
}

func TestIntegrationDocumentsIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Document House A")
	tokenB := signupToken(t, h, "Document House B")

	id := newUUID(t)
	postDocumentsSync(t, h, tokenA, documentsSyncRequest{
		Mutations: []documents.Document{{ID: id, Kind: "document", Status: "draft", Title: "private", UpdatedTs: 100}},
	})

	respB := postDocumentsSync(t, h, tokenB, documentsSyncRequest{Since: 0})
	if _, leaked := findDocument(respB.Documents, id); leaked {
		t.Fatal("household B saw household A's document; RLS leak")
	}
}
