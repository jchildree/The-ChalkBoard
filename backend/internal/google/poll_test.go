package google

import (
	"testing"
	"time"

	"google.golang.org/api/calendar/v3"
)

func TestMapEventTimedEvent(t *testing.T) {
	start := time.Date(2026, 8, 8, 9, 0, 0, 0, time.UTC)
	end := start.Add(time.Hour)
	item := &calendar.Event{
		Id:      "gcal-123",
		Summary: "Soccer practice",
		Start:   &calendar.EventDateTime{DateTime: start.Format(time.RFC3339)},
		End:     &calendar.EventDateTime{DateTime: end.Format(time.RFC3339)},
	}

	got := mapEvent(item)
	if got.ExternalID != "gcal-123" {
		t.Fatalf("external id = %q", got.ExternalID)
	}
	if got.Title != "Soccer practice" {
		t.Fatalf("title = %q", got.Title)
	}
	if got.StartsAt != start.UnixMilli() {
		t.Fatalf("starts_at = %d, want %d", got.StartsAt, start.UnixMilli())
	}
	if got.EndsAt != end.UnixMilli() {
		t.Fatalf("ends_at = %d, want %d", got.EndsAt, end.UnixMilli())
	}
}

func TestMapEventAllDayEvent(t *testing.T) {
	item := &calendar.Event{
		Id:      "gcal-allday",
		Summary: "Holiday",
		Start:   &calendar.EventDateTime{Date: "2026-08-08"},
		End:     &calendar.EventDateTime{Date: "2026-08-09"},
	}
	want := time.Date(2026, 8, 8, 0, 0, 0, 0, time.UTC).UnixMilli()

	got := mapEvent(item)
	if got.StartsAt != want {
		t.Fatalf("all-day starts_at = %d, want %d", got.StartsAt, want)
	}
}
