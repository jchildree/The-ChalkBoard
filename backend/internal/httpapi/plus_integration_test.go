package httpapi

import (
	"net/http"
	"testing"

	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/chalky"
)

func chalkyServer(t *testing.T) http.Handler {
	t.Helper()
	return integrationServerWith(t, func(s *Server, _ *pgxpool.Pool) *Server {
		return s.WithChalky(chalky.NewClient("test-key"))
	})
}

func TestIntegrationChalkyRequiresPlus(t *testing.T) {
	h := chalkyServer(t)
	token := signupToken(t, h, "Free Chalky House")

	code, body, _ := do(t, h, http.MethodPost, "/v1/chalky/chat", token, map[string]any{
		"messages": []map[string]string{{"role": "user", "text": "hi"}},
	})
	if code != http.StatusForbidden || body["error"] != "plus subscription required" {
		t.Fatalf("free chalky = %d %v, want 403 plus subscription required", code, body)
	}
}

func TestIntegrationChalkyPlusPassesGate(t *testing.T) {
	h := chalkyServer(t)
	token := signupToken(t, h, "Plus Chalky House")

	code, _, _ := do(t, h, http.MethodPost, "/v1/entitlement/verify", token,
		map[string]string{"plan": "plus", "purchase_token": "tok"})
	if code != http.StatusOK {
		t.Fatalf("verify status = %d, want 200", code)
	}

	// Empty messages is rejected after the gate, proving the gate passed
	// without calling the upstream API.
	code, body, _ := do(t, h, http.MethodPost, "/v1/chalky/chat", token, map[string]any{"messages": []any{}})
	if code != http.StatusBadRequest {
		t.Fatalf("plus chalky = %d %v, want 400 past the gate", code, body)
	}
}
