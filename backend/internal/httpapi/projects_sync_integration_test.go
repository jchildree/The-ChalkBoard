package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/projects"
)

func findProject(items []projects.Project, id string) (projects.Project, bool) {
	for _, p := range items {
		if p.ID == id {
			return p, true
		}
	}
	return projects.Project{}, false
}

func findStep(items []projects.ProjectStep, id string) (projects.ProjectStep, bool) {
	for _, st := range items {
		if st.ID == id {
			return st, true
		}
	}
	return projects.ProjectStep{}, false
}

func findSupply(items []projects.ProjectSupplyItem, id string) (projects.ProjectSupplyItem, bool) {
	for _, su := range items {
		if su.ID == id {
			return su, true
		}
	}
	return projects.ProjectSupplyItem{}, false
}

func postProjectsSync(t *testing.T, h http.Handler, token string, req projectsSyncRequest) projectsSyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/projects/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("projects sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp projectsSyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode projects sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func TestIntegrationProjectsSyncPushPull(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Proj House")

	projectID := newUUID(t)
	stepID := newUUID(t)
	supplyID := newUUID(t)
	grocery := "grocery-abc"

	resp := postProjectsSync(t, h, token, projectsSyncRequest{
		Since: 0,
		Projects: []projects.Project{{
			ID: projectID, Name: "Treehouse",
			BudgetSpentCents: 1500, BudgetTotalCents: 20000,
			UpdatedTs: 100,
		}},
		Steps: []projects.ProjectStep{{
			ID: stepID, ProjectID: projectID, Name: "Cut boards",
			Note: "use cedar", Done: false, OrderIdx: 2,
			UpdatedTs: 100,
		}},
		Supplies: []projects.ProjectSupplyItem{{
			ID: supplyID, ProjectID: projectID, Name: "Nails",
			Quantity: 3, GroceryItemID: &grocery,
			UpdatedTs: 100,
		}},
	})

	gotP, ok := findProject(resp.Projects, projectID)
	if !ok {
		t.Fatalf("pushed project not returned; projects=%+v", resp.Projects)
	}
	if gotP.Name != "Treehouse" || gotP.BudgetSpentCents != 1500 || gotP.BudgetTotalCents != 20000 {
		t.Fatalf("project roundtrip mismatch: %+v", gotP)
	}

	gotS, ok := findStep(resp.Steps, stepID)
	if !ok {
		t.Fatalf("pushed step not returned; steps=%+v", resp.Steps)
	}
	if gotS.ProjectID != projectID || gotS.Name != "Cut boards" || gotS.Note != "use cedar" || gotS.OrderIdx != 2 || gotS.Done {
		t.Fatalf("step roundtrip mismatch: %+v", gotS)
	}

	gotU, ok := findSupply(resp.Supplies, supplyID)
	if !ok {
		t.Fatalf("pushed supply not returned; supplies=%+v", resp.Supplies)
	}
	if gotU.ProjectID != projectID || gotU.Name != "Nails" || gotU.Quantity != 3 {
		t.Fatalf("supply roundtrip mismatch: %+v", gotU)
	}
	if gotU.GroceryItemID == nil || *gotU.GroceryItemID != grocery {
		t.Fatalf("nullable grocery_item_id lost: %+v", gotU.GroceryItemID)
	}

	if gotP.RowVersion == 0 || gotS.RowVersion == 0 || gotU.RowVersion == 0 {
		t.Fatal("server must assign nonzero row_version to every aggregate row")
	}
	maxVer := gotP.RowVersion
	for _, v := range []int64{gotS.RowVersion, gotU.RowVersion} {
		if v > maxVer {
			maxVer = v
		}
	}
	if resp.Cursor != maxVer {
		t.Fatalf("cursor = %d, want max row_version across all three %d", resp.Cursor, maxVer)
	}
	cursor := resp.Cursor

	replay := postProjectsSync(t, h, token, projectsSyncRequest{
		Since: cursor,
		Projects: []projects.Project{{
			ID: projectID, Name: "Treehouse",
			BudgetSpentCents: 1500, BudgetTotalCents: 20000,
			UpdatedTs: 100,
		}},
		Steps: []projects.ProjectStep{{
			ID: stepID, ProjectID: projectID, Name: "Cut boards",
			Note: "use cedar", OrderIdx: 2, UpdatedTs: 100,
		}},
		Supplies: []projects.ProjectSupplyItem{{
			ID: supplyID, ProjectID: projectID, Name: "Nails",
			Quantity: 3, GroceryItemID: &grocery, UpdatedTs: 100,
		}},
	})
	if len(replay.Projects) != 0 || len(replay.Steps) != 0 || len(replay.Supplies) != 0 {
		t.Fatalf("idempotent replay changed nothing yet returned rows: %+v", replay)
	}
	if replay.Cursor != cursor {
		t.Fatalf("idempotent replay advanced cursor: %d -> %d", cursor, replay.Cursor)
	}
}

func TestIntegrationProjectsIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Proj House A")
	tokenB := signupToken(t, h, "Proj House B")

	projectID := newUUID(t)
	postProjectsSync(t, h, tokenA, projectsSyncRequest{
		Since: 0,
		Projects: []projects.Project{{
			ID: projectID, Name: "Private", UpdatedTs: 100,
		}},
	})

	respB := postProjectsSync(t, h, tokenB, projectsSyncRequest{Since: 0})
	if _, leaked := findProject(respB.Projects, projectID); leaked {
		t.Fatal("household B saw household A's project; RLS leak")
	}
}

func TestIntegrationProjectsSyncStatus(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Status House")
	id := newUUID(t)

	resp := postProjectsSync(t, h, token, projectsSyncRequest{
		Projects: []projects.Project{{ID: id, Name: "Shed", UpdatedTs: 100}},
	})
	got, ok := findProject(resp.Projects, id)
	if !ok || got.Status != "active" {
		t.Fatalf("blank status should default to active: %+v", got)
	}

	resp = postProjectsSync(t, h, token, projectsSyncRequest{
		Projects: []projects.Project{{ID: id, Name: "Shed", Status: "completed", UpdatedTs: 200}},
	})
	got, _ = findProject(resp.Projects, id)
	if got.Status != "completed" {
		t.Fatalf("status = %q, want completed", got.Status)
	}
}
