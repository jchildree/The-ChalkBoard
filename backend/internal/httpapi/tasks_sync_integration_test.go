package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/tasks"
)

func findTask(items []tasks.Task, id string) (tasks.Task, bool) {
	for _, d := range items {
		if d.ID == id {
			return d, true
		}
	}
	return tasks.Task{}, false
}

func postTasksSync(t *testing.T, h http.Handler, token string, req tasksSyncRequest) tasksSyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/tasks/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("tasks sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp tasksSyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode tasks sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationTasksSyncRoundTripAndLWW(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Task House")

	id := newUUID(t)
	resp := postTasksSync(t, h, token, tasksSyncRequest{
		Mutations: []tasks.Task{{ID: id, Name: "Buy milk", Note: "2%", Tag: "URGENT", CreatedAt: 50, UpdatedTs: 100}},
	})
	got, ok := findTask(resp.Tasks, id)
	if !ok || got.Name != "Buy milk" || got.Note != "2%" || got.Tag != "URGENT" || got.Done || got.CreatedAt != 50 {
		t.Fatalf("round trip mismatch: %+v", resp.Tasks)
	}
	if got.RowVersion == 0 || resp.Cursor != got.RowVersion {
		t.Fatalf("row_version/cursor mismatch: rv=%d cursor=%d", got.RowVersion, resp.Cursor)
	}

	done := postTasksSync(t, h, token, tasksSyncRequest{
		Since:     resp.Cursor,
		Mutations: []tasks.Task{{ID: id, Name: "Buy milk", Note: "2%", Tag: "URGENT", Done: true, CreatedAt: 50, UpdatedTs: 200}},
	})
	if got, ok = findTask(done.Tasks, id); !ok || !got.Done {
		t.Fatalf("newer write did not apply: %+v", done.Tasks)
	}

	stale := postTasksSync(t, h, token, tasksSyncRequest{
		Mutations: []tasks.Task{{ID: id, Name: "Old", Tag: "TODAY", UpdatedTs: 150}},
	})
	if got, ok = findTask(stale.Tasks, id); !ok || !got.Done || got.Name != "Buy milk" {
		t.Fatalf("stale write overwrote a newer row: %+v", got)
	}
}

func TestIntegrationTasksSoftDeleteAndIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Task House A")
	tokenB := signupToken(t, h, "Task House B")

	id := newUUID(t)
	first := postTasksSync(t, h, tokenA, tasksSyncRequest{
		Mutations: []tasks.Task{{ID: id, Name: "Fold laundry", Tag: "TODAY", UpdatedTs: 10}},
	})
	del := postTasksSync(t, h, tokenA, tasksSyncRequest{
		Since:     first.Cursor,
		Mutations: []tasks.Task{{ID: id, Name: "Fold laundry", Tag: "TODAY", UpdatedTs: 20, Deleted: true}},
	})
	if got, ok := findTask(del.Tasks, id); !ok || !got.Deleted {
		t.Fatalf("tombstone not returned: %+v", del.Tasks)
	}

	respB := postTasksSync(t, h, tokenB, tasksSyncRequest{})
	if _, leaked := findTask(respB.Tasks, id); leaked {
		t.Fatal("household B saw household A's task; RLS leak")
	}
}
