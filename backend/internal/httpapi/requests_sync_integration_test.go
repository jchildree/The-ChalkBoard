package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/requests"
)

func findRequest(items []requests.Request, id string) (requests.Request, bool) {
	for _, rc := range items {
		if rc.ID == id {
			return rc, true
		}
	}
	return requests.Request{}, false
}

func postRequestsSync(t *testing.T, h http.Handler, token string, req requestsSyncRequest) requestsSyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/requests/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("requests sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp requestsSyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode requests sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationRequestsSyncPushPullApprove(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Request House")

	id := newUUID(t)
	resp := postRequestsSync(t, h, token, requestsSyncRequest{
		Since: 0,
		Mutations: []requests.Request{{
			ID: id, Text: "new cleats", RequestedBy: "Noah", Status: "pending", UpdatedTs: 100,
		}},
	})

	got, ok := findRequest(resp.Requests, id)
	if !ok {
		t.Fatalf("pushed request not returned; requests=%+v", resp.Requests)
	}
	if got.Text != "new cleats" || got.RequestedBy != "Noah" || got.Status != "pending" {
		t.Fatalf("request roundtrip mismatch: %+v", got)
	}
	if got.RowVersion == 0 || resp.Cursor != got.RowVersion {
		t.Fatalf("row_version/cursor mismatch: rv=%d cursor=%d", got.RowVersion, resp.Cursor)
	}

	approved := postRequestsSync(t, h, token, requestsSyncRequest{
		Since: resp.Cursor,
		Mutations: []requests.Request{{
			ID: id, Text: "new cleats", RequestedBy: "Noah", Status: "approved", UpdatedTs: 200,
		}},
	})
	got, ok = findRequest(approved.Requests, id)
	if !ok || got.Status != "approved" {
		t.Fatalf("approval did not propagate: %+v", approved.Requests)
	}
}

func TestIntegrationRequestsIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Request House A")
	tokenB := signupToken(t, h, "Request House B")

	id := newUUID(t)
	postRequestsSync(t, h, tokenA, requestsSyncRequest{
		Since:     0,
		Mutations: []requests.Request{{ID: id, Text: "private", Status: "pending", UpdatedTs: 100}},
	})

	respB := postRequestsSync(t, h, tokenB, requestsSyncRequest{Since: 0})
	if _, leaked := findRequest(respB.Requests, id); leaked {
		t.Fatal("household B saw household A's request; RLS leak")
	}
}
