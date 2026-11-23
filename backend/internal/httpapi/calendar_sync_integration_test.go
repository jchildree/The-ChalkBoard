package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/syncengine"
)

func findEvent(events []syncengine.CalendarEvent, id string) (syncengine.CalendarEvent, bool) {
	for _, e := range events {
		if e.ID == id {
			return e, true
		}
	}
	return syncengine.CalendarEvent{}, false
}

func postCalendarSync(t *testing.T, h http.Handler, token string, req calendarSyncRequest) calendarSyncResponse {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/calendar/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)

	if rec.Code != http.StatusOK {
		t.Fatalf("calendar sync status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp calendarSyncResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode calendar sync response: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func postCalendarSyncStatus(t *testing.T, h http.Handler, token string, req calendarSyncRequest) int {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/calendar/sync", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)
	return rec.Code
}

func TestIntegrationCalendarSyncPushPull(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Cal House")

	id := newUUID(t)
	resp := postCalendarSync(t, h, token, calendarSyncRequest{
		Since: 0,
		Mutations: []syncengine.CalendarEvent{{
			ID: id, Source: "native",
			Title: "Dentist", TitleTs: 100,
			StartsAt: 1000, StartsAtTs: 100,
			EndsAt: 2000, EndsAtTs: 100,
			Priority: 1, PriorityTs: 100,
			Kind: "normal", KindTs: 100,
			IsAppointment: true, IsAppointmentTs: 100,
			Provider: "Dr. Lin", ProviderTs: 100,
			Driver: "Mom", DriverTs: 100,
			PrepNotes: "bring forms", PrepNotesTs: 100,
		}},
	})

	got, ok := findEvent(resp.Events, id)
	if !ok {
		t.Fatalf("pushed event not returned; events=%+v", resp.Events)
	}
	if got.Title != "Dentist" || got.StartsAt != 1000 || got.Priority != 1 {
		t.Fatalf("event roundtrip mismatch: %+v", got)
	}
	if !got.IsAppointment || got.Provider != "Dr. Lin" || got.Driver != "Mom" {
		t.Fatalf("appointment fields lost: %+v", got)
	}
	if got.RowVersion == 0 {
		t.Fatal("server must assign a nonzero row_version")
	}
	if resp.Cursor != got.RowVersion {
		t.Fatalf("cursor = %d, want max row_version %d", resp.Cursor, got.RowVersion)
	}
	cursor := resp.Cursor

	replay := postCalendarSync(t, h, token, calendarSyncRequest{
		Since: cursor,
		Mutations: []syncengine.CalendarEvent{{
			ID: id, Source: "native",
			Title: "Dentist", TitleTs: 100,
			StartsAt: 1000, StartsAtTs: 100,
		}},
	})
	if len(replay.Events) != 0 {
		t.Fatalf("idempotent replay changed nothing yet returned rows: %+v", replay.Events)
	}
	if replay.Cursor != cursor {
		t.Fatalf("idempotent replay advanced cursor: %d -> %d", cursor, replay.Cursor)
	}

	merge := postCalendarSync(t, h, token, calendarSyncRequest{
		Since: cursor,
		Mutations: []syncengine.CalendarEvent{{
			ID: id, Source: "native",
			Title: "old title", TitleTs: 50,
			StartsAt: 3000, StartsAtTs: 300,
		}},
	})
	mergedEv, ok := findEvent(merge.Events, id)
	if !ok {
		t.Fatalf("merged event not returned; events=%+v", merge.Events)
	}
	if mergedEv.Title != "Dentist" {
		t.Fatalf("older title_ts must not overwrite: got %q", mergedEv.Title)
	}
	if mergedEv.StartsAt != 3000 || mergedEv.StartsAtTs != 300 {
		t.Fatalf("newer starts_at_ts should apply: %d@%d", mergedEv.StartsAt, mergedEv.StartsAtTs)
	}
	if merge.Cursor <= cursor {
		t.Fatalf("real change must advance cursor: %d -> %d", cursor, merge.Cursor)
	}
}

func TestIntegrationCalendarIsolation(t *testing.T) {
	h := integrationServer(t)
	tokenA := signupToken(t, h, "Cal House A")
	tokenB := signupToken(t, h, "Cal House B")

	id := newUUID(t)
	postCalendarSync(t, h, tokenA, calendarSyncRequest{
		Since: 0,
		Mutations: []syncengine.CalendarEvent{{
			ID: id, Source: "native", Title: "Private", TitleTs: 100,
		}},
	})

	respB := postCalendarSync(t, h, tokenB, calendarSyncRequest{Since: 0})
	if _, leaked := findEvent(respB.Events, id); leaked {
		t.Fatal("household B saw household A's calendar event; RLS leak")
	}
}

func TestIntegrationCalendarGoogleWriteRejected(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Google Reject House")

	id := newUUID(t)
	req := calendarSyncRequest{
		Since: 0,
		Mutations: []syncengine.CalendarEvent{{
			ID: id, Source: "google",
			Title: "Injected", TitleTs: 100,
		}},
	}

	if code := postCalendarSyncStatus(t, h, token, req); code != http.StatusConflict {
		t.Fatalf("client write to source=google must be rejected with 409, got %d", code)
	}
}

func TestIntegrationCalendarDocumentIDsRoundTrip(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Cal Docs House")

	id := newUUID(t)
	resp := postCalendarSync(t, h, token, calendarSyncRequest{
		Mutations: []syncengine.CalendarEvent{
			{ID: id, Source: "native", Title: "Dentist", TitleTs: 100, DocumentIDs: `["doc-1","doc-2"]`, DocumentIDsTs: 100},
			{ID: newUUID(t), Source: "native", Title: "Old client", TitleTs: 100},
		},
	})
	var got, legacy *syncengine.CalendarEvent
	for i := range resp.Events {
		switch resp.Events[i].Title {
		case "Dentist":
			got = &resp.Events[i]
		case "Old client":
			legacy = &resp.Events[i]
		}
	}
	if got == nil || got.DocumentIDs != `["doc-1","doc-2"]` || got.DocumentIDsTs != 100 {
		t.Fatalf("document_ids did not round trip: %+v", got)
	}
	if legacy == nil || legacy.DocumentIDs != "[]" {
		t.Fatalf("event without document_ids should default to []: %+v", legacy)
	}
}
