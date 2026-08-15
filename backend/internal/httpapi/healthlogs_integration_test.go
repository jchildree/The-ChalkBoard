package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/healthlogs"
)

func postHealthLogsSync(t *testing.T, h http.Handler, token string, req healthLogsSyncRequest) healthLogsSyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/health/logs/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("health logs sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp healthLogsSyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationHealthLogsSyncPushPull(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Health House")

	walkID := newUUID(t)
	weightID := newUUID(t)
	resp := postHealthLogsSync(t, h, token, healthLogsSyncRequest{
		Walks:   []healthlogs.Walk{{ID: walkID, Day: "2026-08-15", Miles: 2.5, LoggedAt: 10, UpdatedTs: 100}},
		Weights: []healthlogs.Weight{{ID: weightID, WeightLbs: 180.0, LoggedAt: 10, UpdatedTs: 100}},
	})

	if len(resp.Walks) != 1 || resp.Walks[0].Miles != 2.5 || resp.Walks[0].RowVersion == 0 {
		t.Fatalf("walk roundtrip mismatch: %+v", resp.Walks)
	}
	if len(resp.Weights) != 1 || resp.Weights[0].WeightLbs != 180.0 || resp.Weights[0].RowVersion == 0 {
		t.Fatalf("weight roundtrip mismatch: %+v", resp.Weights)
	}
	if resp.CursorWalks != resp.Walks[0].RowVersion || resp.CursorWeights != resp.Weights[0].RowVersion {
		t.Fatalf("cursor mismatch: %+v", resp)
	}

	replay := postHealthLogsSync(t, h, token, healthLogsSyncRequest{
		SinceWalks:   resp.CursorWalks,
		SinceWeights: resp.CursorWeights,
	})
	if len(replay.Walks) != 0 || len(replay.Weights) != 0 {
		t.Fatalf("nothing changed but rows returned: %+v", replay)
	}
}

func TestIntegrationHealthLogsIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Health House A")
	tokenB := signupToken(t, h, "Health House B")

	walkID := newUUID(t)
	postHealthLogsSync(t, h, tokenA, healthLogsSyncRequest{
		Walks: []healthlogs.Walk{{ID: walkID, Day: "d", Miles: 1, UpdatedTs: 100}},
	})

	respB := postHealthLogsSync(t, h, tokenB, healthLogsSyncRequest{})
	for _, w := range respB.Walks {
		if w.ID == walkID {
			t.Fatal("household B saw household A's walk; RLS leak")
		}
	}
}
