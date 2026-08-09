package httpapi

import (
	"context"
	"net/http"
	"os"
	"testing"

	"github.com/chalkboard/api/internal/db"
	"github.com/chalkboard/api/internal/syncengine"
)

// signupTokenAndHousehold returns both the session token and the household id
// from one signup, so the test can drive HTTP as the user and also upsert google
// rows directly under that household.
func signupTokenAndHousehold(t *testing.T, h http.Handler, house string) (string, string) {
	t.Helper()
	_, body, _ := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": house,
		"email":          uniqueEmail("gpoll"),
		"display_name":   "Poller",
		"password":       "hunter2hunter2",
	})
	token := body["token"]
	householdID := body["household_id"]
	if token == "" || householdID == "" {
		t.Fatalf("signup missing token/household_id: %+v", body)
	}
	return token, householdID
}

// TestIntegrationGooglePollUpsert feeds a mapped Google event through the same
// UpsertGoogleEvents path the poll worker uses, then confirms a source='google'
// row is visible to the household and that a re-upsert updates in place on
// external_id (rather than inserting a duplicate).
func TestIntegrationGooglePollUpsert(t *testing.T) {
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set; skipping integration test")
	}
	h := integrationServer(t)
	token, householdID := signupTokenAndHousehold(t, h, "Google Poll House")

	pool, err := db.NewPool(context.Background(), url, "chalkboard_app")
	if err != nil {
		t.Fatalf("NewPool: %v", err)
	}
	t.Cleanup(pool.Close)
	sync := syncengine.NewStore(pool)

	events := []syncengine.GoogleEvent{{
		ExternalID: "gcal-evt-1",
		Title:      "Imported Standup",
		StartsAt:   1_000_000,
		EndsAt:     1_003_600,
	}}
	if err := sync.UpsertGoogleEvents(context.Background(), householdID, 500, events); err != nil {
		t.Fatalf("upsert google events: %v", err)
	}

	resp := postCalendarSync(t, h, token, calendarSyncRequest{Since: 0})
	found := findGoogleEvent(resp.Events, "gcal-evt-1")
	if found == nil {
		t.Fatalf("google row not returned; events=%+v", resp.Events)
	}
	if found.Source != "google" {
		t.Fatalf("source = %q, want google", found.Source)
	}
	if found.Title != "Imported Standup" || found.StartsAt != 1_000_000 {
		t.Fatalf("mapping mismatch: %+v", *found)
	}
	if found.IsAppointment || found.Priority != 0 || found.Kind != "normal" {
		t.Fatalf("import defaults wrong: %+v", *found)
	}

	reupsert := []syncengine.GoogleEvent{{
		ExternalID: "gcal-evt-1",
		Title:      "Imported Standup (moved)",
		StartsAt:   2_000_000,
		EndsAt:     2_003_600,
	}}
	if err := sync.UpsertGoogleEvents(context.Background(), householdID, 600, reupsert); err != nil {
		t.Fatalf("re-upsert: %v", err)
	}
	resp2 := postCalendarSync(t, h, token, calendarSyncRequest{Since: 0})
	count := 0
	for _, e := range resp2.Events {
		if e.ExternalID == "gcal-evt-1" {
			count++
			if e.Title != "Imported Standup (moved)" || e.StartsAt != 2_000_000 {
				t.Fatalf("re-upsert did not update in place: %+v", e)
			}
		}
	}
	if count != 1 {
		t.Fatalf("external_id key must upsert in place, found %d rows", count)
	}
}

func findGoogleEvent(events []syncengine.CalendarEvent, externalID string) *syncengine.CalendarEvent {
	for i := range events {
		if events[i].ExternalID == externalID {
			return &events[i]
		}
	}
	return nil
}
