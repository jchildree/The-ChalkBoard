package httpapi

import (
	"context"
	"net/http"
	"strings"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/entitlement"
)

func verifyToken(t *testing.T, h http.Handler, session, purchase string) (int, string) {
	t.Helper()
	code, _, raw := do(t, h, http.MethodPost, "/v1/entitlement/verify", session, map[string]string{"purchase_token": purchase})
	return code, raw
}

func isPlusNow(t *testing.T, h http.Handler, session string) bool {
	t.Helper()
	_, _, raw := do(t, h, http.MethodGet, "/v1/entitlement", session, nil)
	return strings.Contains(raw, `"plan":"plus"`) && strings.Contains(raw, `"status":"active"`)
}

func TestIntegrationPurchaseChecks(t *testing.T) {
	h := integrationServer(t)
	a := signupToken(t, h, "Buyer House")
	b := signupToken(t, h, "Copycat House")

	if code, _ := verifyToken(t, h, a, "bogus"); code != http.StatusBadRequest || isPlusNow(t, h, a) {
		t.Fatalf("unknown purchase must be refused, got %d", code)
	}
	if code, _ := verifyToken(t, h, a, "lapsed"); code != http.StatusOK || isPlusNow(t, h, a) {
		t.Fatalf("lapsed purchase must not grant Plus, got %d", code)
	}

	token := newUUID(t)
	if code, _ := verifyToken(t, h, a, token); code != http.StatusOK || !isPlusNow(t, h, a) {
		t.Fatalf("valid purchase must grant Plus, got %d", code)
	}
	if code, _ := verifyToken(t, h, b, token); code != http.StatusConflict || isPlusNow(t, h, b) {
		t.Fatalf("a purchase must not unlock a second household, got %d", code)
	}
}

func TestIntegrationPurchasesUnavailableWithoutPlayKey(t *testing.T) {
	h := integrationServerWith(t, func(s *Server, _ *pgxpool.Pool) *Server { return s.WithPlayVerifier(nil) })
	session := signupToken(t, h, "No Key House")
	if code, _ := verifyToken(t, h, session, newUUID(t)); code != http.StatusServiceUnavailable || isPlusNow(t, h, session) {
		t.Fatalf("verify without a Play key must be refused, got %d", code)
	}
}

func TestIntegrationPlusEndsWhenPlayStopsConfirming(t *testing.T) {
	confirmed := true
	h := integrationServerWith(t, func(s *Server, _ *pgxpool.Pool) *Server {
		return s.WithPlayVerifier(func(context.Context, string) (entitlement.Purchase, error) {
			return entitlement.Purchase{Entitled: confirmed, ExpiresMs: time.Now().Add(150 * time.Millisecond).UnixMilli()}, nil
		})
	})
	session := signupToken(t, h, "Cancelling House")
	if code, _ := verifyToken(t, h, session, newUUID(t)); code != http.StatusOK || !isPlusNow(t, h, session) {
		t.Fatalf("setup: Plus should start, got %d", code)
	}
	time.Sleep(300 * time.Millisecond)
	if !isPlusNow(t, h, session) {
		t.Fatal("a renewed subscription must stay Plus past its old expiry")
	}
	confirmed = false
	time.Sleep(300 * time.Millisecond)
	if isPlusNow(t, h, session) {
		t.Fatal("Plus must end once Play stops confirming it")
	}
}
