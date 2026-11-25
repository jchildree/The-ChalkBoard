package syncengine

import (
	"context"
	"encoding/json"
	"errors"

	"github.com/jackc/pgx/v5"

	"github.com/chalkboard/api/internal/db"
)

// GoogleEvent is the mapped shape the B2 poller upserts. Google rows are
// server-owned: they carry source='google' and are keyed by ExternalID within
// a household. is_appointment=false, priority=0, kind='normal' for imports.
type GoogleEvent struct {
	ExternalID string
	Title      string
	StartsAt   int64
	EndsAt     int64
}

const selectGoogleEventByExternal = `
SELECT id FROM calendar_events
WHERE household_id = $1 AND source = 'google' AND external_id = $2`

// UpsertGoogleEvents writes mapped Google events into calendar_events under
// householdID as source='google', keyed by external_id. It bypasses the client
// read-only guard (google rows ARE allowed server-side) but still rides RLS via
// the household tx. now is the client wall-clock stamp used for every *_ts so a
// later poll updating a changed field wins the LWW merge on the client.
func (s *Store) UpsertGoogleEvents(ctx context.Context, householdID string, now int64, events []GoogleEvent) error {
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		for _, e := range events {
			id, err := googleEventID(ctx, tx, householdID, e.ExternalID)
			if err != nil {
				return err
			}
			if _, err := tx.Exec(ctx, upsertEvent,
				id, householdID, "google", &e.ExternalID,
				e.Title, now, e.StartsAt, now,
				e.EndsAt, now, 0, now,
				"normal", now, false, now,
				"", now, "", now,
				"", now, "[]", 0, false, now,
				false, now,
			); err != nil {
				return err
			}
		}
		return nil
	})
}

func googleEventID(ctx context.Context, tx pgx.Tx, householdID, externalID string) (string, error) {
	var id string
	err := tx.QueryRow(ctx, selectGoogleEventByExternal, householdID, externalID).Scan(&id)
	if err == nil {
		return id, nil
	}
	if errors.Is(err, pgx.ErrNoRows) {
		var newID string
		if err := tx.QueryRow(ctx, "SELECT gen_random_uuid()").Scan(&newID); err != nil {
			return "", err
		}
		return newID, nil
	}
	return "", err
}

// CalendarEvent is the wire and storage shape of a syncable calendar event.
// Every mutable field carries its own client wall-clock millisecond stamp (*Ts)
// used for per-field last-write-wins. RowVersion is server-assigned; clients
// send 0. Source is 'native' (client-writable) or 'google' (server-owned).
type CalendarEvent struct {
	ID              string `json:"id"`
	Source          string `json:"source"`
	ExternalID      string `json:"external_id"`
	Title           string `json:"title"`
	TitleTs         int64  `json:"title_ts"`
	StartsAt        int64  `json:"starts_at"`
	StartsAtTs      int64  `json:"starts_at_ts"`
	EndsAt          int64  `json:"ends_at"`
	EndsAtTs        int64  `json:"ends_at_ts"`
	Priority        int    `json:"priority"`
	PriorityTs      int64  `json:"priority_ts"`
	Kind            string `json:"kind"`
	KindTs          int64  `json:"kind_ts"`
	IsAppointment   bool   `json:"is_appointment"`
	IsAppointmentTs int64  `json:"is_appointment_ts"`
	Provider        string `json:"provider"`
	ProviderTs      int64  `json:"provider_ts"`
	Driver          string `json:"driver"`
	DriverTs        int64  `json:"driver_ts"`
	PrepNotes       string `json:"prep_notes"`
	PrepNotesTs     int64  `json:"prep_notes_ts"`
	DocumentIDs     string `json:"document_ids"`
	DocumentIDsTs   int64  `json:"document_ids_ts"`
	AutoShifted     bool   `json:"auto_shifted"`
	AutoShiftedTs   int64  `json:"auto_shifted_ts"`
	Deleted         bool   `json:"deleted"`
	DeletedTs       int64  `json:"deleted_ts"`
	RowVersion      int64  `json:"row_version"`
}

// normalizeDocumentIDs returns s when it is a JSON array of strings, else "[]"
// (older clients omit the field; garbage must not reach the text column).
func normalizeDocumentIDs(s string) string {
	var ids []string
	if json.Unmarshal([]byte(s), &ids) != nil || ids == nil {
		return "[]"
	}
	return s
}

// mergeCalendarEvent folds an incoming mutation into a stored row using
// per-field last-write-wins on each field's timestamp. It returns the merged
// row and whether any field actually changed (a caller advances row_version
// only then).
func mergeCalendarEvent(stored, incoming CalendarEvent) (CalendarEvent, bool) {
	merged := stored
	changed := false

	if incoming.TitleTs > stored.TitleTs {
		merged.Title = incoming.Title
		merged.TitleTs = incoming.TitleTs
		changed = true
	}

	if incoming.StartsAtTs > stored.StartsAtTs {
		merged.StartsAt = incoming.StartsAt
		merged.StartsAtTs = incoming.StartsAtTs
		changed = true
	}

	if incoming.EndsAtTs > stored.EndsAtTs {
		merged.EndsAt = incoming.EndsAt
		merged.EndsAtTs = incoming.EndsAtTs
		changed = true
	}

	if incoming.PriorityTs > stored.PriorityTs {
		merged.Priority = incoming.Priority
		merged.PriorityTs = incoming.PriorityTs
		changed = true
	}

	if incoming.KindTs > stored.KindTs {
		merged.Kind = incoming.Kind
		merged.KindTs = incoming.KindTs
		changed = true
	}

	if incoming.IsAppointmentTs > stored.IsAppointmentTs {
		merged.IsAppointment = incoming.IsAppointment
		merged.IsAppointmentTs = incoming.IsAppointmentTs
		changed = true
	}

	if incoming.ProviderTs > stored.ProviderTs {
		merged.Provider = incoming.Provider
		merged.ProviderTs = incoming.ProviderTs
		changed = true
	}

	if incoming.DriverTs > stored.DriverTs {
		merged.Driver = incoming.Driver
		merged.DriverTs = incoming.DriverTs
		changed = true
	}

	if incoming.PrepNotesTs > stored.PrepNotesTs {
		merged.PrepNotes = incoming.PrepNotes
		merged.PrepNotesTs = incoming.PrepNotesTs
		changed = true
	}

	if incoming.DocumentIDsTs > stored.DocumentIDsTs {
		merged.DocumentIDs = incoming.DocumentIDs
		merged.DocumentIDsTs = incoming.DocumentIDsTs
		changed = true
	}

	if incoming.AutoShiftedTs > stored.AutoShiftedTs {
		merged.AutoShifted = incoming.AutoShifted
		merged.AutoShiftedTs = incoming.AutoShiftedTs
		changed = true
	}

	if incoming.DeletedTs > stored.DeletedTs {
		merged.Deleted = incoming.Deleted
		merged.DeletedTs = incoming.DeletedTs
		changed = true
	}

	return merged, changed
}
