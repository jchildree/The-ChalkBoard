package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/health"
)

func findLog(logs []health.HealthLog, day string) (health.HealthLog, bool) {
	for _, l := range logs {
		if l.Day == day {
			return l, true
		}
	}
	return health.HealthLog{}, false
}

func postHealthSteps(t *testing.T, h http.Handler, token string, req healthStepsRequest) health.HealthLog {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/health/steps", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("health steps status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp health.HealthLog
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode health steps response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func getHealthSteps(t *testing.T, h http.Handler, token, since string) healthStepsListResponse {
	t.Helper()
	httpReq := httptest.NewRequest(http.MethodGet, "/v1/health/steps?since="+since, nil)
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("health steps list status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp healthStepsListResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode health steps list response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationHealthStepsUpsert(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Health House")

	day := "2026-08-09"
	first := postHealthSteps(t, h, token, healthStepsRequest{
		Day: day, Steps: 1000, ActiveKcal: 50, ActiveMin: 10, UpdatedAt: 100,
	})
	if first.Day != day || first.Steps != 1000 || first.ActiveKcal != 50 || first.ActiveMin != 10 {
		t.Fatalf("first upsert roundtrip mismatch: %+v", first)
	}

	second := postHealthSteps(t, h, token, healthStepsRequest{
		Day: day, Steps: 2500, ActiveKcal: 120, ActiveMin: 25, UpdatedAt: 200,
	})
	if second.Steps != 2500 || second.ActiveKcal != 120 || second.ActiveMin != 25 {
		t.Fatalf("second upsert should win whole row: %+v", second)
	}

	list := getHealthSteps(t, h, token, day)
	got, ok := findLog(list.Logs, day)
	if !ok {
		t.Fatalf("upserted log not returned; logs=%+v", list.Logs)
	}
	count := 0
	for _, l := range list.Logs {
		if l.Day == day {
			count++
		}
	}
	if count != 1 {
		t.Fatalf("upsert must keep exactly one row for the day, got %d", count)
	}
	if got.Steps != 2500 || got.ActiveKcal != 120 || got.ActiveMin != 25 {
		t.Fatalf("stored row must reflect second write: %+v", got)
	}
}

func TestIntegrationHealthIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Health House A")
	tokenB := signupToken(t, h, "Health House B")

	day := "2026-08-09"
	postHealthSteps(t, h, tokenA, healthStepsRequest{
		Day: day, Steps: 5000, ActiveKcal: 200, ActiveMin: 40, UpdatedAt: 100,
	})

	listB := getHealthSteps(t, h, tokenB, day)
	if _, leaked := findLog(listB.Logs, day); leaked {
		t.Fatal("household B saw household A's health log; RLS leak")
	}
}
