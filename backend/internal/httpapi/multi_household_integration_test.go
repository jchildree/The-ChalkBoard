package httpapi

import (
	"encoding/json"
	"net/http"
	"strings"
	"testing"
)

func myHouseholds(t *testing.T, h http.Handler, token string) []householdJSON {
	t.Helper()
	code, _, raw := do(t, h, http.MethodGet, "/v1/me/households", token, nil)
	if code != http.StatusOK {
		t.Fatalf("my households = %d, want 200: %s", code, raw)
	}
	var out struct {
		Households []householdJSON `json:"households"`
	}
	if err := json.Unmarshal([]byte(raw), &out); err != nil {
		t.Fatalf("decode households: %v", err)
	}
	return out.Households
}

func newInviteCode(t *testing.T, h http.Handler, adminToken string) string {
	t.Helper()
	code, body, _ := do(t, h, http.MethodPost, "/v1/invites", adminToken, map[string]string{"role": "adult"})
	if code != http.StatusCreated {
		t.Fatalf("create invite = %d, want 201", code)
	}
	return body["code"]
}

func TestIntegrationExistingUserJoinsSecondFamily(t *testing.T) {
	h := integrationServer(t)
	email := uniqueEmail("multi")
	code, body, _ := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "Home One", "email": email, "display_name": "Pat", "password": "hunter2hunter2",
	})
	if code != http.StatusCreated {
		t.Fatalf("signup = %d, want 201", code)
	}
	tokenOne, homeOne := body["token"], body["household_id"]
	tokenOther := signupToken(t, h, "Home Two")
	invite := newInviteCode(t, h, tokenOther)

	code, body, _ = do(t, h, http.MethodPost, "/v1/me/households/join", tokenOne, map[string]string{"code": invite})
	if code != http.StatusCreated || body["token"] == "" || body["household_id"] == homeOne {
		t.Fatalf("join = %d %v, want 201 with a new household", code, body)
	}
	tokenTwo, homeTwo := body["token"], body["household_id"]

	if got := myHouseholds(t, h, tokenTwo); len(got) != 2 {
		t.Fatalf("households after join = %d, want 2", len(got))
	}
	for _, hh := range myHouseholds(t, h, tokenOne) {
		if hh.Current != (hh.HouseholdID == homeOne) {
			t.Fatalf("current flag wrong for %+v", hh)
		}
	}

	if code, _, _ := do(t, h, http.MethodPost, "/v1/me/households/join", tokenOne, map[string]string{"code": invite}); code != http.StatusConflict {
		t.Fatalf("same person, same code = %d, want 409", code)
	}
	// One code adds more than one person, typed in either case.
	second := signupToken(t, h, "Home Three")
	if code, _, raw := do(t, h, http.MethodPost, "/v1/me/households/join", second,
		map[string]string{"code": strings.ToLower(invite)}); code != http.StatusCreated {
		t.Fatalf("second person, same code = %d, want 201: %s", code, raw)
	}
	if code, _, _ := do(t, h, http.MethodPost, "/v1/me/households/join", tokenTwo,
		map[string]string{"code": newInviteCode(t, h, tokenOther)}); code != http.StatusConflict {
		t.Fatalf("joining a family twice = %d, want 409", code)
	}

	code, body, _ = do(t, h, http.MethodPost, "/v1/me/households/switch", tokenTwo, map[string]string{"household_id": homeOne})
	if code != http.StatusOK || body["household_id"] != homeOne {
		t.Fatalf("switch = %d %v, want 200 into the first family", code, body)
	}
	if code, _, _ := do(t, h, http.MethodGet, "/v1/me", tokenTwo, nil); code != http.StatusUnauthorized {
		t.Fatalf("old session after switch = %d, want 401", code)
	}
	if code, _, _ := do(t, h, http.MethodPost, "/v1/me/households/switch", body["token"],
		map[string]string{"household_id": homeTwo}); code != http.StatusOK {
		t.Fatalf("switch back = %d, want 200", code)
	}

	if code, _, _ := do(t, h, http.MethodPost, "/v1/auth/login", "", map[string]string{
		"email": email, "password": "hunter2hunter2",
	}); code != http.StatusOK {
		t.Fatalf("login with two families = %d, want 200", code)
	}
}

func TestIntegrationSwitchToStrangerFamilyRefused(t *testing.T) {
	h := integrationServer(t)
	code, body, _ := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "Mine", "email": uniqueEmail("solo"), "display_name": "Solo", "password": "hunter2hunter2",
	})
	if code != http.StatusCreated {
		t.Fatalf("signup = %d", code)
	}
	_, strangerHome := signupTokenAndHousehold(t, h, "Stranger")
	if code, _, _ := do(t, h, http.MethodPost, "/v1/me/households/switch", body["token"],
		map[string]string{"household_id": strangerHome}); code != http.StatusNotFound {
		t.Fatalf("switch to a family not joined = %d, want 404", code)
	}
}

func TestIntegrationSignupWithExistingEmailStillConflicts(t *testing.T) {
	h := integrationServer(t)
	email := uniqueEmail("dup")
	payload := map[string]string{"household_name": "A", "email": email, "display_name": "D", "password": "hunter2hunter2"}
	if code, _, _ := do(t, h, http.MethodPost, "/v1/households", "", payload); code != http.StatusCreated {
		t.Fatalf("first signup = %d, want 201", code)
	}
	if code, _, _ := do(t, h, http.MethodPost, "/v1/households", "", payload); code != http.StatusConflict {
		t.Fatalf("second signup with same email = %d, want 409", code)
	}
}
