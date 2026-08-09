package syncengine

// CalendarEvent is the wire and storage shape of a syncable calendar event.
// Every mutable field carries its own client wall-clock millisecond stamp (*Ts)
// used for per-field last-write-wins. RowVersion is server-assigned; clients
// send 0. Source is 'native' (client-writable) or 'google' (server-owned).
type CalendarEvent struct {
	ID            string `json:"id"`
	Source        string `json:"source"`
	ExternalID    string `json:"external_id"`
	Title         string `json:"title"`
	TitleTs       int64  `json:"title_ts"`
	StartsAt      int64  `json:"starts_at"`
	StartsAtTs    int64  `json:"starts_at_ts"`
	EndsAt        int64  `json:"ends_at"`
	EndsAtTs      int64  `json:"ends_at_ts"`
	Priority      int    `json:"priority"`
	PriorityTs    int64  `json:"priority_ts"`
	Kind          string `json:"kind"`
	KindTs        int64  `json:"kind_ts"`
	IsAppointment bool   `json:"is_appointment"`
	IsAppointmentTs int64 `json:"is_appointment_ts"`
	Provider      string `json:"provider"`
	ProviderTs    int64  `json:"provider_ts"`
	Driver        string `json:"driver"`
	DriverTs      int64  `json:"driver_ts"`
	PrepNotes     string `json:"prep_notes"`
	PrepNotesTs   int64  `json:"prep_notes_ts"`
	AutoShifted   bool   `json:"auto_shifted"`
	AutoShiftedTs int64  `json:"auto_shifted_ts"`
	Deleted       bool   `json:"deleted"`
	DeletedTs     int64  `json:"deleted_ts"`
	RowVersion    int64  `json:"row_version"`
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
