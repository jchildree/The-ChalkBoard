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

func TestIntegrationFounderCode(t *testing.T) {
	h := integrationServerWith(t, func(s *Server, _ *pgxpool.Pool) *Server {
		return s.WithFounderCode("chalk-first").WithPlayVerifier(func(context.Context, string) (entitlement.Purchase, error) {
			return entitlement.Purchase{Entitled: true, ExpiresMs: time.Now().Add(time.Hour).UnixMilli()}, nil
		})
	})
	session := signupToken(t, h, "Founding House")
	redeem := func(code string) int {
		c, _, _ := do(t, h, http.MethodPost, "/v1/entitlement/founder", session, map[string]string{"code": code})
		return c
	}
	if c := redeem("wrong"); c != http.StatusForbidden || isPlusNow(t, h, session) {
		t.Fatalf("a wrong code must be refused, got %d", c)
	}
	if c := redeem(" CHALK-FIRST "); c != http.StatusOK || !isPlusNow(t, h, session) {
		t.Fatalf("the founder code must grant Plus, got %d", c)
	}
	if code, raw := verifyToken(t, h, session, newUUID(t)); code != http.StatusOK || !strings.Contains(raw, `"founder":true`) {
		t.Fatalf("a purchase must not replace Founders, got %d %s", code, raw)
	}
	_, _, raw := do(t, h, http.MethodGet, "/v1/entitlement", session, nil)
	if !strings.Contains(raw, `"founder":true`) {
		t.Fatalf("Founders must stay Founders, got %s", raw)
	}
}

func TestIntegrationFounderCodeOffWhenUnset(t *testing.T) {
	h := integrationServer(t)
	session := signupToken(t, h, "No Code House")
	if c, _, _ := do(t, h, http.MethodPost, "/v1/entitlement/founder", session, map[string]string{"code": ""}); c != http.StatusNotFound {
		t.Fatalf("redeeming with no server code must be 404, got %d", c)
	}
}
