package httpapi

import (
	"net/http"
	"net/http/httptest"
	"net/url"
	"strings"
	"testing"
)

func TestIntegrationDeleteAccount(t *testing.T) {
	h := integrationServer(t)
	const password = "correcthorse1"
	adminEmail, adultEmail := uniqueEmail("del-admin"), uniqueEmail("del-adult")

	code, body, raw := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "Delete House", "email": adminEmail, "display_name": "Admin", "password": password,
	})
	if code != http.StatusCreated {
		t.Fatalf("signup = %d %s", code, raw)
	}
	admin := body["token"]
	_, body, raw = do(t, h, http.MethodPost, "/v1/invites", admin, map[string]string{"role": "adult"})
	code, body, raw = do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code": body["code"], "email": adultEmail, "display_name": "Adult", "password": password,
	})
	if code != http.StatusCreated {
		t.Fatalf("accept = %d %s", code, raw)
	}
	adult := body["token"]

	// Step history is the per-person data with no foreign key, so give the adult some.
	code, _, raw = do(t, h, http.MethodPost, "/v1/health/steps", adult, map[string]any{
		"day": "2026-11-01", "steps": 10, "active_kcal": 1, "active_min": 1, "updated_at": 1,
	})
	if code != http.StatusOK {
		t.Fatalf("steps = %d %s", code, raw)
	}

	code, _, _ = do(t, h, http.MethodPost, "/v1/me/delete", adult, map[string]string{"password": "wrong"})
	if code != http.StatusForbidden {
		t.Fatalf("wrong password = %d, want 403", code)
	}
	code, _, raw = do(t, h, http.MethodPost, "/v1/me/delete", adult, map[string]string{"password": password})
	if code != http.StatusNoContent {
		t.Fatalf("delete adult = %d %s", code, raw)
	}
	if code, _, _ = do(t, h, http.MethodGet, "/v1/me", adult, nil); code != http.StatusUnauthorized {
		t.Fatalf("deleted adult still signed in: %d", code)
	}
	if code, _, _ = do(t, h, http.MethodGet, "/v1/me", admin, nil); code != http.StatusOK {
		t.Fatalf("admin should be unaffected: %d", code)
	}

	_, _, raw = do(t, h, http.MethodGet, "/v1/health/steps?since=2026-01-01", admin, nil)
	if strings.Contains(raw, "2026-11-01") {
		t.Fatalf("deleted member's steps remain: %s", raw)
	}

	// The last admin goes through the web form, which takes the whole household with it.
	form := url.Values{"email": {adminEmail}, "password": {password}, "confirm": {"yes"}}
	req := httptest.NewRequest(http.MethodPost, "/delete-account", strings.NewReader(form.Encode()))
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("web delete = %d %s", rec.Code, rec.Body.String())
	}
	if code, _, _ = do(t, h, http.MethodGet, "/v1/me", admin, nil); code != http.StatusUnauthorized {
		t.Fatalf("deleted admin still signed in: %d", code)
	}
	code, _, _ = do(t, h, http.MethodPost, "/v1/auth/login", "", map[string]string{"email": adminEmail, "password": password})
	if code != http.StatusUnauthorized {
		t.Fatalf("login after delete = %d, want 401", code)
	}
}
