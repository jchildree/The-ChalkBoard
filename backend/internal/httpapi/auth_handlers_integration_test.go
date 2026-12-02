package httpapi

import (
	"bytes"
	"context"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/auth"
	"github.com/chalkboard/api/internal/db"
	"github.com/chalkboard/api/internal/entitlement"
	"github.com/chalkboard/api/internal/syncengine"
)

func integrationServer(t *testing.T) http.Handler {
	t.Helper()
	return integrationServerWith(t, func(s *Server, _ *pgxpool.Pool) *Server { return s })
}

func integrationServerWith(t *testing.T, configure func(*Server, *pgxpool.Pool) *Server) http.Handler {
	t.Helper()
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set; skipping integration test")
	}
	if err := db.Migrate(context.Background(), url); err != nil {
		t.Fatalf("Migrate: %v", err)
	}
	pool, err := db.NewPool(context.Background(), url, "chalkboard_app")
	if err != nil {
		t.Fatalf("NewPool: %v", err)
	}
	t.Cleanup(pool.Close)
	return configure(NewServer(pool, auth.NewStore(pool), syncengine.NewStore(pool)).WithPlayVerifier(fakePlay), pool).Router()
}

func fakePlay(_ context.Context, token string) (entitlement.Purchase, error) {
	switch token {
	case "bogus":
		return entitlement.Purchase{}, entitlement.ErrInvalid
	case "lapsed":
		return entitlement.Purchase{ExpiresMs: time.Now().Add(-time.Hour).UnixMilli()}, nil
	}
	return entitlement.Purchase{Entitled: true, ExpiresMs: time.Now().Add(time.Hour).UnixMilli()}, nil
}

func uniqueEmail(prefix string) string {
	p, _, _ := auth.NewSessionToken()
	return prefix + "-" + p[:12] + "@example.test"
}

func do(t *testing.T, h http.Handler, method, path, token string, payload any) (int, map[string]string, string) {
	t.Helper()
	var buf bytes.Buffer
	if payload != nil {
		if err := json.NewEncoder(&buf).Encode(payload); err != nil {
			t.Fatalf("encode: %v", err)
		}
	}
	req := httptest.NewRequest(method, path, &buf)
	req.Header.Set("Content-Type", "application/json")
	if token != "" {
		req.Header.Set("Authorization", "Bearer "+token)
	}
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, req)

	raw := rec.Body.String()
	var body map[string]string
	if strings.TrimSpace(raw) != "" {
		_ = json.Unmarshal([]byte(raw), &body)
	}
	return rec.Code, body, raw
}

func assertNoPgLeak(t *testing.T, raw string) {
	t.Helper()
	for _, frag := range []string{"SQLSTATE", "pq", "pgx", "violates", "constraint", "pgconn"} {
		if strings.Contains(strings.ToLower(raw), strings.ToLower(frag)) {
			t.Fatalf("response body leaks pg detail %q: %s", frag, raw)
		}
	}
}

func TestIntegrationSignupAndLogin(t *testing.T) {
	h := integrationServer(t)
	email := uniqueEmail("signup")

	code, body, _ := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "House A",
		"email":          email,
		"display_name":   "Alice",
		"password":       "hunter2hunter2",
	})
	if code != http.StatusCreated {
		t.Fatalf("signup status = %d, want 201", code)
	}
	if body["token"] == "" {
		t.Fatal("signup returned empty token")
	}

	code, _, raw := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "House A2",
		"email":          email,
		"display_name":   "Alice2",
		"password":       "hunter2hunter2",
	})
	if code != http.StatusConflict {
		t.Fatalf("re-signup status = %d, want 409", code)
	}
	assertNoPgLeak(t, raw)

	code, _, _ = do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "Short",
		"email":          uniqueEmail("short"),
		"display_name":   "Sh",
		"password":       "short",
	})
	if code != http.StatusBadRequest {
		t.Fatalf("short-password status = %d, want 400", code)
	}

	code, body, _ = do(t, h, http.MethodPost, "/v1/auth/login", "", map[string]string{
		"email":    email,
		"password": "hunter2hunter2",
	})
	if code != http.StatusOK {
		t.Fatalf("login status = %d, want 200", code)
	}
	if body["token"] == "" {
		t.Fatal("login returned empty token")
	}

	code, _, raw = do(t, h, http.MethodPost, "/v1/auth/login", "", map[string]string{
		"email":    email,
		"password": "wrongpassword1",
	})
	if code != http.StatusUnauthorized {
		t.Fatalf("wrong-password login status = %d, want 401", code)
	}
	assertNoPgLeak(t, raw)

	code, _, raw = do(t, h, http.MethodPost, "/v1/auth/login", "", map[string]string{
		"email":    uniqueEmail("nobody"),
		"password": "hunter2hunter2",
	})
	if code != http.StatusUnauthorized {
		t.Fatalf("unknown-email login status = %d, want 401", code)
	}
	assertNoPgLeak(t, raw)
}

func TestIntegrationLogoutRevokesSession(t *testing.T) {
	h := integrationServer(t)

	_, body, _ := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "House Logout",
		"email":          uniqueEmail("logout"),
		"display_name":   "Lou",
		"password":       "hunter2hunter2",
	})
	token := body["token"]
	if token == "" {
		t.Fatal("signup returned empty token")
	}

	code, _, _ := do(t, h, http.MethodPost, "/v1/invites", "", map[string]string{"role": "adult"})
	if code != http.StatusUnauthorized {
		t.Fatalf("authed route without token status = %d, want 401", code)
	}

	code, _, _ = do(t, h, http.MethodPost, "/v1/invites", "not-a-real-token", map[string]string{"role": "adult"})
	if code != http.StatusUnauthorized {
		t.Fatalf("authed route bad token status = %d, want 401", code)
	}

	code, _, _ = do(t, h, http.MethodPost, "/v1/auth/logout", token, nil)
	if code != http.StatusNoContent {
		t.Fatalf("logout status = %d, want 204", code)
	}

	code, _, _ = do(t, h, http.MethodPost, "/v1/invites", token, map[string]string{"role": "adult"})
	if code != http.StatusUnauthorized {
		t.Fatalf("reused revoked token status = %d, want 401", code)
	}
}

func TestIntegrationInviteFlow(t *testing.T) {
	h := integrationServer(t)

	inviterEmail := uniqueEmail("inviter")
	_, body, _ := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "House Invite",
		"email":          inviterEmail,
		"display_name":   "Ivan",
		"password":       "hunter2hunter2",
	})
	token := body["token"]
	inviterHousehold := body["household_id"]
	if token == "" {
		t.Fatal("signup returned empty token")
	}

	code, _, _ := do(t, h, http.MethodPost, "/v1/invites", token, map[string]string{"role": "wizard"})
	if code != http.StatusBadRequest {
		t.Fatalf("invalid-role invite status = %d, want 400", code)
	}

	code, body, _ = do(t, h, http.MethodPost, "/v1/invites", token, map[string]string{"role": "adult"})
	if code != http.StatusCreated {
		t.Fatalf("create invite status = %d, want 201", code)
	}
	inviteCode := body["code"]
	if inviteCode == "" {
		t.Fatal("create invite returned empty code")
	}

	code, body, _ = do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code":         inviteCode,
		"email":        uniqueEmail("invitee"),
		"display_name": "Ida",
		"password":     "hunter2hunter2",
	})
	if code != http.StatusCreated {
		t.Fatalf("accept invite status = %d, want 201", code)
	}
	if body["household_id"] != inviterHousehold {
		t.Fatalf("invitee household = %s, want inviter household %s", body["household_id"], inviterHousehold)
	}
	if body["token"] == "" {
		t.Fatal("accept invite returned empty token")
	}

	code, _, raw := do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code":         inviteCode,
		"email":        uniqueEmail("invitee2"),
		"display_name": "Ida2",
		"password":     "hunter2hunter2",
	})
	if code != http.StatusBadRequest {
		t.Fatalf("reuse invite status = %d, want 400", code)
	}
	assertNoPgLeak(t, raw)

	code, _, raw = do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code":         "definitely-not-a-real-code",
		"email":        uniqueEmail("invitee3"),
		"display_name": "Ida3",
		"password":     "hunter2hunter2",
	})
	if code != http.StatusBadRequest {
		t.Fatalf("bad-code invite status = %d, want 400", code)
	}
	assertNoPgLeak(t, raw)

	code, body, _ = do(t, h, http.MethodPost, "/v1/invites", token, map[string]string{"role": "adult"})
	if code != http.StatusCreated {
		t.Fatalf("create dup-email invite status = %d, want 201", code)
	}
	dupInviteCode := body["code"]

	code, _, raw = do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code":         dupInviteCode,
		"email":        inviterEmail,
		"display_name": "Ida4",
		"password":     "hunter2hunter2",
	})
	if code != http.StatusConflict {
		t.Fatalf("duplicate-email accept status = %d, want 409", code)
	}
	assertNoPgLeak(t, raw)
}
