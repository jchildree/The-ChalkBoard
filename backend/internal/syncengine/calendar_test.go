package syncengine

import "testing"

func TestMergeCalendarEventPerFieldLWW(t *testing.T) {
	stored := CalendarEvent{
		ID:    "a",
		Title: "Dentist", TitleTs: 100,
		StartsAt: 1000, StartsAtTs: 100,
		Priority: 0, PriorityTs: 100,
		Kind: "normal", KindTs: 100,
		DeletedTs: 100,
	}
	incoming := CalendarEvent{
		ID:    "a",
		Title: "Dentist (moved)", TitleTs: 200,
		StartsAt: 500, StartsAtTs: 50,
		Priority: 1, PriorityTs: 50,
		Kind: "meal", KindTs: 50,
		DeletedTs: 50,
	}

	merged, changed := mergeCalendarEvent(stored, incoming)
	if !changed {
		t.Fatal("expected changed=true")
	}
	if merged.Title != "Dentist (moved)" || merged.TitleTs != 200 {
		t.Fatalf("title should adopt newer ts: got %q@%d", merged.Title, merged.TitleTs)
	}
	if merged.StartsAt != 1000 || merged.StartsAtTs != 100 {
		t.Fatalf("starts_at should keep stored (newer ts): got %d@%d", merged.StartsAt, merged.StartsAtTs)
	}
	if merged.Priority != 0 || merged.Kind != "normal" {
		t.Fatalf("older priority/kind must not overwrite: got priority=%d kind=%q", merged.Priority, merged.Kind)
	}
}

func TestMergeCalendarEventNoChangeWhenOlder(t *testing.T) {
	stored := CalendarEvent{
		ID: "a", Title: "Dentist", TitleTs: 100,
		StartsAtTs: 100, EndsAtTs: 100, PriorityTs: 100, KindTs: 100,
		IsAppointmentTs: 100, ProviderTs: 100, DriverTs: 100,
		PrepNotesTs: 100, AutoShiftedTs: 100, DeletedTs: 100,
	}
	incoming := CalendarEvent{
		ID: "a", Title: "old", TitleTs: 50,
		StartsAtTs: 50, EndsAtTs: 50, PriorityTs: 50, KindTs: 50,
		IsAppointmentTs: 50, ProviderTs: 50, DriverTs: 50,
		PrepNotesTs: 50, AutoShiftedTs: 50, DeletedTs: 50,
	}

	_, changed := mergeCalendarEvent(stored, incoming)
	if changed {
		t.Fatal("expected changed=false when all incoming ts are older")
	}
}

func TestMergeCalendarEventAppointmentFields(t *testing.T) {
	stored := CalendarEvent{ID: "a"}
	incoming := CalendarEvent{
		ID:            "a",
		IsAppointment: true, IsAppointmentTs: 300,
		Provider: "Dr. Lin", ProviderTs: 300,
		Driver: "Mom", DriverTs: 300,
		PrepNotes: "bring forms", PrepNotesTs: 300,
	}

	merged, changed := mergeCalendarEvent(stored, incoming)
	if !changed {
		t.Fatal("expected changed=true")
	}
	if !merged.IsAppointment || merged.Provider != "Dr. Lin" || merged.Driver != "Mom" || merged.PrepNotes != "bring forms" {
		t.Fatalf("appointment fields should apply: %+v", merged)
	}
}

func TestMergeCalendarEventTombstone(t *testing.T) {
	stored := CalendarEvent{ID: "a", Title: "Dentist", TitleTs: 100, Deleted: false, DeletedTs: 100}
	incoming := CalendarEvent{ID: "a", Deleted: true, DeletedTs: 200}

	merged, changed := mergeCalendarEvent(stored, incoming)
	if !changed {
		t.Fatal("expected changed=true for newer deleted_ts")
	}
	if !merged.Deleted || merged.DeletedTs != 200 {
		t.Fatalf("tombstone should apply: deleted=%v@%d", merged.Deleted, merged.DeletedTs)
	}
	if merged.Title != "Dentist" {
		t.Fatal("deletion is a tombstone; other fields untouched")
	}
}

func TestMergeCalendarEventIdempotentReplay(t *testing.T) {
	stored := CalendarEvent{
		ID: "a", Title: "Dentist", TitleTs: 100,
		StartsAtTs: 100, EndsAtTs: 100, PriorityTs: 100, KindTs: 100,
		IsAppointmentTs: 100, ProviderTs: 100, DriverTs: 100,
		PrepNotesTs: 100, AutoShiftedTs: 100, DeletedTs: 100,
	}

	_, changed := mergeCalendarEvent(stored, stored)
	if changed {
		t.Fatal("replaying an identical row must report changed=false")
	}
}

func TestNormalizeDocumentIDs(t *testing.T) {
	cases := map[string]string{"": "[]", "garbage": "[]", "null": "[]", "{}": "[]", "[]": "[]", `["a","b"]`: `["a","b"]`}
	for in, want := range cases {
		if got := normalizeDocumentIDs(in); got != want {
			t.Errorf("normalizeDocumentIDs(%q) = %q, want %q", in, got, want)
		}
	}
}

func TestMergeCalendarEventDocumentIDsLWW(t *testing.T) {
	stored := CalendarEvent{ID: "a", DocumentIDs: `["x"]`, DocumentIDsTs: 100}
	older, changed := mergeCalendarEvent(stored, CalendarEvent{ID: "a", DocumentIDs: `["y"]`, DocumentIDsTs: 50})
	if changed || older.DocumentIDs != `["x"]` {
		t.Fatalf("older write must not apply: %+v", older)
	}
	newer, changed := mergeCalendarEvent(stored, CalendarEvent{ID: "a", DocumentIDs: `["y"]`, DocumentIDsTs: 200})
	if !changed || newer.DocumentIDs != `["y"]` {
		t.Fatalf("newer write must apply: %+v", newer)
	}
}
