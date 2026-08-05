package httpapi

import (
	"bytes"
	"crypto/rand"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/syncengine"
)

func newUUID(t *testing.T) string {
	t.Helper()
	var b [16]byte
	if _, err := rand.Read(b[:]); err != nil {
		t.Fatalf("rand: %v", err)
	}
	b[6] = (b[6] & 0x0f) | 0x40
	b[8] = (b[8] & 0x3f) | 0x80
	return fmt.Sprintf("%x-%x-%x-%x-%x", b[0:4], b[4:6], b[6:8], b[8:10], b[10:16])
}

func postSync(t *testing.T, h http.Handler, token string, req syncRequest) syncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp syncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func signupToken(t *testing.T, h http.Handler, house string) string {
	t.Helper()
	_, body, _ := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": house,
		"email":          uniqueEmail("sync"),
		"display_name":   "Syncer",
		"password":       "hunter2hunter2",
	})
	token := body["token"]
	if token == "" {
		t.Fatal("signup returned empty token")
	}
	return token
}

func findItem(items []syncengine.Item, id string) (syncengine.Item, bool) {
	for _, it := range items {
		if it.ID == id {
			return it, true
		}
	}
	return syncengine.Item{}, false
}

func TestIntegrationSyncPushPullAndIsolation(t *testing.T) {
	h := integrationServer(t)

	tokenA := signupToken(t, h, "Sync House A")
	tokenB := signupToken(t, h, "Sync House B")

	idA := newUUID(t)
	resp := postSync(t, h, tokenA, syncRequest{
		Since: 0,
		Mutations: []syncengine.Item{{
			ID: idA, Name: "milk", NameTs: 100,
			Quantity: 2, QuantityTs: 100,
		}},
	})
	got, ok := findItem(resp.Items, idA)
	if !ok {
		t.Fatalf("pushed item not returned; items=%+v", resp.Items)
	}
	if got.Name != "milk" || got.Quantity != 2 {
		t.Fatalf("item roundtrip mismatch: %+v", got)
	}
	if got.RowVersion == 0 {
		t.Fatal("server must assign a nonzero row_version")
	}
	if resp.Cursor != got.RowVersion {
		t.Fatalf("cursor = %d, want max row_version %d", resp.Cursor, got.RowVersion)
	}
	cursorA := resp.Cursor

	respB := postSync(t, h, tokenB, syncRequest{Since: 0})
	if _, leaked := findItem(respB.Items, idA); leaked {
		t.Fatal("household B saw household A's item; RLS leak")
	}

	pull := postSync(t, h, tokenA, syncRequest{Since: cursorA})
	if len(pull.Items) != 0 {
		t.Fatalf("pull at latest cursor should be empty, got %+v", pull.Items)
	}
	if pull.Cursor != cursorA {
		t.Fatalf("empty pull cursor = %d, want unchanged %d", pull.Cursor, cursorA)
	}

	replay := postSync(t, h, tokenA, syncRequest{
		Since: cursorA,
		Mutations: []syncengine.Item{{
			ID: idA, Name: "milk", NameTs: 100,
			Quantity: 2, QuantityTs: 100,
		}},
	})
	if len(replay.Items) != 0 {
		t.Fatalf("idempotent replay changed nothing yet returned rows: %+v", replay.Items)
	}
	if replay.Cursor != cursorA {
		t.Fatalf("idempotent replay advanced cursor: %d -> %d", cursorA, replay.Cursor)
	}

	merge := postSync(t, h, tokenA, syncRequest{
		Since: cursorA,
		Mutations: []syncengine.Item{{
			ID: idA, Name: "old name", NameTs: 50,
			Checked: true, CheckedTs: 300,
		}},
	})
	mergedItem, ok := findItem(merge.Items, idA)
	if !ok {
		t.Fatalf("merged item not returned; items=%+v", merge.Items)
	}
	if mergedItem.Name != "milk" {
		t.Fatalf("older name_ts must not overwrite: got %q", mergedItem.Name)
	}
	if !mergedItem.Checked || mergedItem.CheckedTs != 300 {
		t.Fatalf("newer checked_ts should apply: checked=%v@%d", mergedItem.Checked, mergedItem.CheckedTs)
	}
	if merge.Cursor <= cursorA {
		t.Fatalf("real change must advance cursor: %d -> %d", cursorA, merge.Cursor)
	}
}
