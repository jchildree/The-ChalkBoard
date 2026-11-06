package httpapi

import (
	"net/http"
	"testing"

	"github.com/chalkboard/api/internal/requests"
)

func kidToken(t *testing.T, h http.Handler, adultToken string) string {
	t.Helper()
	code, body, _ := do(t, h, http.MethodPost, "/v1/invites", adultToken, map[string]string{"role": "kid"})
	if code != http.StatusCreated {
		t.Fatalf("create kid invite = %d, want 201", code)
	}
	code, body, _ = do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code": body["code"], "email": uniqueEmail("kid"), "display_name": "Noah", "password": "hunter2hunter2",
	})
	if code != http.StatusCreated || body["token"] == "" {
		t.Fatalf("accept kid invite = %d, want 201 with token", code)
	}
	return body["token"]
}

func TestIntegrationMeReportsRole(t *testing.T) {
	h := integrationServer(t)
	adult := signupToken(t, h, "Me House")
	kid := kidToken(t, h, adult)

	if code, body, _ := do(t, h, http.MethodGet, "/v1/me", adult, nil); code != http.StatusOK || body["role"] != "admin" {
		t.Fatalf("adult /me = %d %v, want 200 admin", code, body)
	}
	if code, body, _ := do(t, h, http.MethodGet, "/v1/me", kid, nil); code != http.StatusOK || body["role"] != "kid" {
		t.Fatalf("kid /me = %d %v, want 200 kid", code, body)
	}
	if code, _, _ := do(t, h, http.MethodGet, "/v1/me", "", nil); code != http.StatusUnauthorized {
		t.Fatalf("anonymous /me = %d, want 401", code)
	}
}

func requestsSyncStatus(t *testing.T, h http.Handler, token string, req requestsSyncRequest) int {
	t.Helper()
	code, _, _ := do(t, h, http.MethodPost, "/v1/requests/sync", token, req)
	return code
}

func TestIntegrationKidCannotApproveRequests(t *testing.T) {
	h := integrationServer(t)
	adult := signupToken(t, h, "Kid Rules House")
	kid := kidToken(t, h, adult)

	id := newUUID(t)
	pending := requests.Request{ID: id, Text: "cleats", RequestedBy: "Noah", Status: "pending", UpdatedTs: 100}

	if code := requestsSyncStatus(t, h, kid, requestsSyncRequest{Mutations: []requests.Request{pending}}); code != http.StatusOK {
		t.Fatalf("kid creates pending request = %d, want 200", code)
	}

	approved := pending
	approved.Status, approved.UpdatedTs = "approved", 200
	if code := requestsSyncStatus(t, h, kid, requestsSyncRequest{Mutations: []requests.Request{approved}}); code != http.StatusForbidden {
		t.Fatalf("kid approves own request = %d, want 403", code)
	}

	selfApproved := requests.Request{ID: newUUID(t), Text: "bike", Status: "approved", UpdatedTs: 100}
	if code := requestsSyncStatus(t, h, kid, requestsSyncRequest{Mutations: []requests.Request{selfApproved}}); code != http.StatusForbidden {
		t.Fatalf("kid creates approved request = %d, want 403", code)
	}

	resp := postRequestsSync(t, h, adult, requestsSyncRequest{Mutations: []requests.Request{approved}})
	if got, ok := findRequest(resp.Requests, id); !ok || got.Status != "approved" {
		t.Fatalf("adult approval failed: %+v", resp.Requests)
	}
}
