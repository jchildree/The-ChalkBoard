package httpapi

import (
	"encoding/json"
	"net/http"
	"strings"
	"testing"
)

type memberRow struct {
	ID          string `json:"id"`
	DisplayName string `json:"display_name"`
	LoginName   string `json:"login_name"`
	Role        string `json:"role"`
}

func listMembers(t *testing.T, h http.Handler, token string) []memberRow {
	t.Helper()
	code, _, raw := do(t, h, http.MethodGet, "/v1/household/members", token, nil)
	if code != http.StatusOK {
		t.Fatalf("list members = %d, want 200: %s", code, raw)
	}
	var out struct {
		Members []memberRow `json:"members"`
	}
	if err := json.Unmarshal([]byte(raw), &out); err != nil {
		t.Fatalf("decode members: %v", err)
	}
	return out.Members
}

func acceptInvite(t *testing.T, h http.Handler, adminToken, role, identifier string) (int, string) {
	t.Helper()
	code, body, _ := do(t, h, http.MethodPost, "/v1/invites", adminToken, map[string]string{"role": role})
	if code != http.StatusCreated {
		t.Fatalf("create %s invite = %d, want 201", role, code)
	}
	code, body, _ = do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code": body["code"], "email": identifier, "display_name": "Member", "password": "hunter2hunter2",
	})
	return code, body["token"]
}

func TestIntegrationKidSignsInWithUsername(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Username House")
	username := "noah" + uniqueEmail("")[1:6]

	code, kid := acceptInvite(t, h, admin, "kid", username)
	if code != http.StatusCreated || kid == "" {
		t.Fatalf("kid accept with username = %d, want 201", code)
	}

	code, body, _ := do(t, h, http.MethodPost, "/v1/auth/login", "", map[string]string{
		"email": username, "password": "hunter2hunter2",
	})
	if code != http.StatusOK || body["token"] == "" {
		t.Fatalf("kid login by username = %d, want 200", code)
	}
	if code, body, _ := do(t, h, http.MethodGet, "/v1/me", kid, nil); code != http.StatusOK || body["role"] != "kid" {
		t.Fatalf("kid /me = %d %v, want kid", code, body)
	}
}

func TestIntegrationAdultCannotUseKidUsername(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Adult Name House")

	if code, _ := acceptInvite(t, h, admin, "adult", "sneaky"+uniqueEmail("")[1:6]); code == http.StatusCreated {
		t.Fatal("adult invite accepted with a kid-style username")
	}
	if code, _, _ := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "X", "email": "kidish@kid.chalkboard", "display_name": "X", "password": "hunter2hunter2",
	}); code != http.StatusBadRequest {
		t.Fatalf("signup with kid suffix = %d, want 400", code)
	}
}

func TestIntegrationKidRouteAccess(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Kid Routes House")
	_, kid := acceptInvite(t, h, admin, "kid", "kidr"+uniqueEmail("")[1:6])

	for _, path := range []string{"/v1/recipes/sync", "/v1/shopping/list/sync", "/v1/meal-plan/sync", "/v1/household/allergens/sync", "/v1/prices"} {
		method := http.MethodPost
		if path == "/v1/meal-plan/sync" || path == "/v1/prices" {
			method = http.MethodGet
		}
		if code, _, _ := do(t, h, method, path, kid, map[string]any{}); code != http.StatusForbidden {
			t.Errorf("kid %s %s = %d, want 403", method, path, code)
		}
	}
	for _, path := range []string{"/v1/projects/sync", "/v1/calendar/sync", "/v1/requests/sync", "/v1/health/logs/sync"} {
		if code, _, raw := do(t, h, http.MethodPost, path, kid, map[string]any{"since": 0}); code == http.StatusForbidden || code == http.StatusUnauthorized {
			t.Errorf("kid POST %s = %d, want allowed: %s", path, code, raw)
		}
	}
	if code, _, _ := do(t, h, http.MethodGet, "/v1/household/members", kid, nil); code != http.StatusForbidden {
		t.Errorf("kid list members = %d, want 403", code)
	}
}

func TestIntegrationAdultCannotManageFamily(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Adult Rules House")
	_, adult := acceptInvite(t, h, admin, "adult", uniqueEmail("adult"))

	if code, _, _ := do(t, h, http.MethodPost, "/v1/invites", adult, map[string]string{"role": "kid"}); code != http.StatusForbidden {
		t.Errorf("adult create invite = %d, want 403", code)
	}
	if code, _, _ := do(t, h, http.MethodGet, "/v1/invites", adult, nil); code != http.StatusForbidden {
		t.Errorf("adult list invites = %d, want 403", code)
	}
	if got := len(listMembers(t, h, adult)); got != 2 {
		t.Errorf("adult sees %d members, want 2", got)
	}
}

func TestIntegrationInviteListAndRevoke(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Invite Mgmt House")

	_, body, _ := do(t, h, http.MethodPost, "/v1/invites", admin, map[string]string{"role": "kid"})
	id, code := body["id"], body["code"]

	_, _, raw := do(t, h, http.MethodGet, "/v1/invites", admin, nil)
	var list struct {
		Invites []struct {
			ID, Code, Role string
		} `json:"invites"`
	}
	if err := json.Unmarshal([]byte(raw), &list); err != nil || len(list.Invites) != 1 || list.Invites[0].Code != code {
		t.Fatalf("pending invites = %s (err %v), want the one created", raw, err)
	}

	if c, _, _ := do(t, h, http.MethodDelete, "/v1/invites/"+id, admin, nil); c != http.StatusNoContent {
		t.Fatalf("revoke = %d, want 204", c)
	}
	if c, _, _ := do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code": code, "email": "revoked" + uniqueEmail("")[1:6], "display_name": "X", "password": "hunter2hunter2",
	}); c == http.StatusCreated {
		t.Fatal("revoked invite still accepted")
	}
}

func TestIntegrationPromoteDemoteRemove(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Roles House")
	_, adult := acceptInvite(t, h, admin, "adult", uniqueEmail("dad"))

	var adminID, adultID string
	for _, m := range listMembers(t, h, admin) {
		if m.Role == "admin" {
			adminID = m.ID
		} else {
			adultID = m.ID
		}
	}

	// The only admin cannot demote or remove themself.
	if c, _, _ := do(t, h, http.MethodPatch, "/v1/household/members/"+adminID, admin, map[string]string{"role": "adult"}); c != http.StatusConflict {
		t.Errorf("demote last admin = %d, want 409", c)
	}
	if c, _, _ := do(t, h, http.MethodDelete, "/v1/household/members/"+adminID, admin, nil); c != http.StatusConflict {
		t.Errorf("remove last admin = %d, want 409", c)
	}

	// Promote the second adult, then the first admin may step down.
	if c, _, _ := do(t, h, http.MethodPatch, "/v1/household/members/"+adultID, admin, map[string]string{"role": "admin"}); c != http.StatusNoContent {
		t.Fatalf("promote = %d, want 204", c)
	}
	if c, body, _ := do(t, h, http.MethodGet, "/v1/me", adult, nil); c != http.StatusOK || body["role"] != "admin" {
		t.Fatalf("promoted /me = %d %v, want admin", c, body)
	}
	if c, _, _ := do(t, h, http.MethodPatch, "/v1/household/members/"+adminID, admin, map[string]string{"role": "adult"}); c != http.StatusNoContent {
		t.Errorf("demote with another admin = %d, want 204", c)
	}

	// Removing a member ends their session.
	if c, _, _ := do(t, h, http.MethodDelete, "/v1/household/members/"+adminID, adult, nil); c != http.StatusNoContent {
		t.Fatalf("remove member = %d, want 204", c)
	}
	if c, _, _ := do(t, h, http.MethodGet, "/v1/me", admin, nil); c != http.StatusUnauthorized {
		t.Errorf("removed member /me = %d, want 401", c)
	}
}

func TestIntegrationMeIncludesDisplayName(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Name House")
	if code, body, _ := do(t, h, http.MethodGet, "/v1/me", admin, nil); code != http.StatusOK || body["display_name"] != "Syncer" {
		t.Fatalf("/me = %d %v, want display_name Syncer", code, body)
	}
}

func TestIntegrationAdminRenamesFamily(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Mistyped Famly")
	_, kid := acceptInvite(t, h, admin, "kid", "rae"+uniqueEmail("")[1:6])

	if code, _, _ := do(t, h, http.MethodPatch, "/v1/household", kid, map[string]string{"name": "Nope"}); code != http.StatusForbidden {
		t.Fatalf("kid rename = %d, want 403", code)
	}
	if code, _, _ := do(t, h, http.MethodPatch, "/v1/household", admin, map[string]string{"name": "  "}); code != http.StatusBadRequest {
		t.Fatalf("blank rename = %d, want 400", code)
	}
	if code, _, raw := do(t, h, http.MethodPatch, "/v1/household", admin, map[string]string{"name": " The Smiths "}); code != http.StatusNoContent {
		t.Fatalf("admin rename = %d, want 204: %s", code, raw)
	}
	_, _, raw := do(t, h, http.MethodGet, "/v1/me/households", admin, nil)
	if !strings.Contains(raw, `"name":"The Smiths"`) {
		t.Fatalf("family not renamed: %s", raw)
	}
}

func TestIntegrationAdminRenamesMember(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Name Fix House")
	_, kid := acceptInvite(t, h, admin, "kid", "pip"+uniqueEmail("")[1:6])
	members := listMembers(t, h, admin)
	var adminID string
	for _, m := range members {
		if m.Role == "admin" {
			adminID = m.ID
		}
	}

	if code, _, _ := do(t, h, http.MethodPut, "/v1/household/members/"+adminID+"/name", kid, map[string]string{"display_name": "Nope"}); code != http.StatusForbidden {
		t.Fatalf("kid rename = %d, want 403", code)
	}
	if code, _, _ := do(t, h, http.MethodPut, "/v1/household/members/"+adminID+"/name", admin, map[string]string{"display_name": " "}); code != http.StatusBadRequest {
		t.Fatalf("blank name = %d, want 400", code)
	}
	if code, _, _ := do(t, h, http.MethodPut, "/v1/household/members/00000000-0000-0000-0000-000000000000/name", admin, map[string]string{"display_name": "Ghost"}); code != http.StatusNotFound {
		t.Fatalf("unknown member = %d, want 404", code)
	}
	if code, _, raw := do(t, h, http.MethodPut, "/v1/household/members/"+adminID+"/name", admin, map[string]string{"display_name": " Joe "}); code != http.StatusNoContent {
		t.Fatalf("admin rename = %d, want 204: %s", code, raw)
	}
	for _, m := range listMembers(t, h, admin) {
		if m.ID == adminID {
			if m.DisplayName != "Joe" {
				t.Fatalf("display name = %q, want Joe", m.DisplayName)
			}
			return
		}
	}
	t.Fatal("renamed member missing from list")
}
