package httpapi

import (
	"fmt"
	"net/http"
	"strings"
	"testing"
	"time"
)

func TestIntegrationKidChoreLimits(t *testing.T) {
	h := integrationServer(t)
	const password = "correcthorse1"

	code, body, raw := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "Chore House", "email": uniqueEmail("chore"), "display_name": "Parent", "password": password,
	})
	if code != http.StatusCreated {
		t.Fatalf("signup = %d %s", code, raw)
	}
	parent := body["token"]
	_, body, _ = do(t, h, http.MethodPost, "/v1/invites", parent, map[string]string{"role": "kid"})
	username := fmt.Sprintf("kid%d", time.Now().UnixNano())
	code, body, raw = do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code": body["code"], "email": username, "display_name": "Kid", "password": password,
	})
	if code != http.StatusCreated {
		t.Fatalf("accept = %d %s", code, raw)
	}
	kid, kidID := body["token"], body["user_id"]

	const mine, other, added = "0b0e8f2a-1111-4c1e-9a11-000000000001", "0b0e8f2a-1111-4c1e-9a11-000000000002", "0b0e8f2a-1111-4c1e-9a11-000000000003"
	chore := func(id, name, assignee, done string, ts int) map[string]any {
		return map[string]any{
			"id": id, "name": name, "note": "", "tag": "CHORE", "done": false, "created_at": 1,
			"updated_ts": ts, "deleted": false, "row_version": 0,
			"assignee_id": assignee, "assignee_name": "x", "days": 127, "done_days": done,
		}
	}
	sync := func(token string, muts ...map[string]any) string {
		code, _, raw := do(t, h, http.MethodPost, "/v1/tasks/sync", token, map[string]any{"since": 0, "mutations": muts})
		if code != http.StatusOK {
			t.Fatalf("sync = %d %s", code, raw)
		}
		return raw
	}
	// Task ids are global, so clear any rows left by an earlier run against the same database.
	suffix := kidID[len(kidID)-12:]
	ids := func(id string) string { return id[:24] + suffix }

	sync(parent, chore(ids(mine), "Bins", kidID, "", 10), chore(ids(other), "Dishes", "someone-else", "", 10))
	raw = sync(kid,
		chore(ids(mine), "Renamed", kidID, "2026-11-30", 20),
		chore(ids(other), "Dishes", "someone-else", "2026-11-30", 20),
		chore(ids(added), "Invented", kidID, "", 20),
	)
	if !strings.Contains(raw, `"done_days":"2026-11-30"`) || strings.Count(raw, "2026-11-30") != 1 {
		t.Fatalf("kid should tick only their own chore: %s", raw)
	}
	if strings.Contains(raw, "Renamed") || strings.Contains(raw, "Invented") {
		t.Fatalf("kid renamed or added a chore: %s", raw)
	}
}
