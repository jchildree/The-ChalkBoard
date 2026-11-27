package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/workouts"
)

func findWorkout(items []workouts.Workout, id string) (workouts.Workout, bool) {
	for _, d := range items {
		if d.ID == id {
			return d, true
		}
	}
	return workouts.Workout{}, false
}

func postWorkoutsSync(t *testing.T, h http.Handler, token string, req workoutsSyncRequest) workoutsSyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/workouts/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("workouts sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp workoutsSyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode workouts sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationWorkoutsSyncRoundTripAndLWW(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Workout House")

	id := newUUID(t)
	resp := postWorkoutsSync(t, h, token, workoutsSyncRequest{
		Mutations: []workouts.Workout{{ID: id, Name: "Run", Day: "2026-11-27", Minutes: 30, Notes: "easy", LoggedAt: 50, UpdatedTs: 100}},
	})
	got, ok := findWorkout(resp.Workouts, id)
	if !ok || got.Name != "Run" || got.Day != "2026-11-27" || got.Minutes != 30 || got.Notes != "easy" || got.LoggedAt != 50 {
		t.Fatalf("round trip mismatch: %+v", resp.Workouts)
	}
	if got.RowVersion == 0 || resp.Cursor != got.RowVersion {
		t.Fatalf("row_version/cursor mismatch: rv=%d cursor=%d", got.RowVersion, resp.Cursor)
	}

	newer := postWorkoutsSync(t, h, token, workoutsSyncRequest{
		Since:     resp.Cursor,
		Mutations: []workouts.Workout{{ID: id, Name: "Run", Day: "2026-11-27", Minutes: 45, LoggedAt: 50, UpdatedTs: 200}},
	})
	if got, ok = findWorkout(newer.Workouts, id); !ok || got.Minutes != 45 {
		t.Fatalf("newer write did not apply: %+v", newer.Workouts)
	}

	stale := postWorkoutsSync(t, h, token, workoutsSyncRequest{
		Mutations: []workouts.Workout{{ID: id, Name: "Old", UpdatedTs: 150}},
	})
	if got, ok = findWorkout(stale.Workouts, id); !ok || got.Minutes != 45 || got.Name != "Run" {
		t.Fatalf("stale write overwrote a newer row: %+v", got)
	}
}

func TestIntegrationWorkoutsSoftDeleteAndIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Workout House A")
	tokenB := signupToken(t, h, "Workout House B")

	id := newUUID(t)
	first := postWorkoutsSync(t, h, tokenA, workoutsSyncRequest{
		Mutations: []workouts.Workout{{ID: id, Name: "Yoga", Day: "2026-11-27", Minutes: 20, UpdatedTs: 10}},
	})
	del := postWorkoutsSync(t, h, tokenA, workoutsSyncRequest{
		Since:     first.Cursor,
		Mutations: []workouts.Workout{{ID: id, Name: "Yoga", Day: "2026-11-27", Minutes: 20, UpdatedTs: 20, Deleted: true}},
	})
	if got, ok := findWorkout(del.Workouts, id); !ok || !got.Deleted {
		t.Fatalf("tombstone not returned: %+v", del.Workouts)
	}

	respB := postWorkoutsSync(t, h, tokenB, workoutsSyncRequest{})
	if _, leaked := findWorkout(respB.Workouts, id); leaked {
		t.Fatal("household B saw household A's workout; RLS leak")
	}
}
