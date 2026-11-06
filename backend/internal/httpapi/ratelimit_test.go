package httpapi

import (
	"context"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/go-chi/chi/v5/middleware"

	"github.com/chalkboard/api/internal/auth"
)

// limitedRouter wraps a no-op handler in RealIP + a 1-per-minute limiter,
// matching how the auth routes sit behind Caddy in production.
func limitedRouter() http.Handler {
	rl := newRateLimiter(1, time.Minute)
	ok := http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		w.WriteHeader(http.StatusOK)
	})
	return middleware.RealIP(rl.Middleware(ok))
}

func forwardedRequest(clientIP string) *http.Request {
	req := httptest.NewRequest(http.MethodPost, "/v1/auth/login", nil)
	req.RemoteAddr = "172.18.0.5:41234" // the reverse proxy
	req.Header.Set("X-Forwarded-For", clientIP)
	return req
}

func TestRateLimiterSeparatesForwardedClients(t *testing.T) {
	h := limitedRouter()

	first := httptest.NewRecorder()
	h.ServeHTTP(first, forwardedRequest("203.0.113.1"))
	if first.Code != http.StatusOK {
		t.Fatalf("client A first request: status %d, want 200", first.Code)
	}

	other := httptest.NewRecorder()
	h.ServeHTTP(other, forwardedRequest("203.0.113.2"))
	if other.Code != http.StatusOK {
		t.Fatalf("client B was throttled by client A's bucket: status %d", other.Code)
	}

	again := httptest.NewRecorder()
	h.ServeHTTP(again, forwardedRequest("203.0.113.1"))
	if again.Code != http.StatusTooManyRequests {
		t.Fatalf("client A second request: status %d, want 429", again.Code)
	}
}

func TestRateLimiterEvictsExpiredEntries(t *testing.T) {
	rl := newRateLimiter(1, time.Millisecond)
	rl.allow("203.0.113.1")
	rl.allow("203.0.113.2")
	time.Sleep(5 * time.Millisecond)

	rl.allow("203.0.113.3")

	rl.mu.Lock()
	defer rl.mu.Unlock()
	if n := len(rl.entries); n != 1 {
		t.Fatalf("entries = %d after window elapsed, want 1", n)
	}
}

func TestClientIP(t *testing.T) {
	cases := map[string]string{
		"203.0.113.1:5555": "203.0.113.1",
		"203.0.113.1":      "203.0.113.1",
		"[2001:db8::1]:80": "2001:db8::1",
		"2001:db8::1":      "2001:db8::1",
	}
	for remote, want := range cases {
		if got := clientIP(remote); got != want {
			t.Errorf("clientIP(%q) = %q, want %q", remote, got, want)
		}
	}
}

func householdRequest(householdID string) *http.Request {
	r := httptest.NewRequest(http.MethodPost, "/v1/chalky/chat", nil)
	ctx := context.WithValue(r.Context(), principalKey, auth.Principal{HouseholdID: householdID, UserID: "u"})
	return r.WithContext(ctx)
}

func TestPerHouseholdLimitsEachHouseholdSeparately(t *testing.T) {
	rl := newRateLimiter(2, time.Hour)
	h := rl.PerHousehold(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		w.WriteHeader(http.StatusOK)
	}))

	for i := 0; i < 2; i++ {
		rec := httptest.NewRecorder()
		h.ServeHTTP(rec, householdRequest("house-a"))
		if rec.Code != http.StatusOK {
			t.Fatalf("house-a request %d: status %d, want 200", i+1, rec.Code)
		}
	}

	over := httptest.NewRecorder()
	h.ServeHTTP(over, householdRequest("house-a"))
	if over.Code != http.StatusTooManyRequests {
		t.Fatalf("house-a over budget: status %d, want 429", over.Code)
	}
	if got := over.Header().Get("Retry-After"); got != "3600" {
		t.Fatalf("Retry-After = %q, want 3600", got)
	}

	other := httptest.NewRecorder()
	h.ServeHTTP(other, householdRequest("house-b"))
	if other.Code != http.StatusOK {
		t.Fatalf("house-b was throttled by house-a's budget: status %d", other.Code)
	}
}

func TestPerHouseholdRejectsMissingPrincipal(t *testing.T) {
	h := newRateLimiter(1, time.Hour).PerHousehold(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		t.Fatal("handler ran without a principal")
	}))
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httptest.NewRequest(http.MethodPost, "/v1/chalky/chat", nil))
	if rec.Code != http.StatusUnauthorized {
		t.Fatalf("status %d, want 401", rec.Code)
	}
}
