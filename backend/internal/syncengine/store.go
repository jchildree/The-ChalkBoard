package syncengine

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

const selectItemForUpdate = `
SELECT id, name, name_ts, checked, checked_ts, quantity, quantity_ts, deleted, deleted_ts, row_version
FROM items WHERE id = $1 FOR UPDATE`

const upsertItem = `
INSERT INTO items (id, household_id, name, name_ts, checked, checked_ts, quantity, quantity_ts, deleted, deleted_ts, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, nextval('item_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name, name_ts = EXCLUDED.name_ts,
    checked = EXCLUDED.checked, checked_ts = EXCLUDED.checked_ts,
    quantity = EXCLUDED.quantity, quantity_ts = EXCLUDED.quantity_ts,
    deleted = EXCLUDED.deleted, deleted_ts = EXCLUDED.deleted_ts,
    row_version = EXCLUDED.row_version`

const selectSince = `
SELECT id, name, name_ts, checked, checked_ts, quantity, quantity_ts, deleted, deleted_ts, row_version
FROM items WHERE row_version > $1 ORDER BY row_version`

const calendarEventCols = `id, source, external_id, title, title_ts, starts_at, starts_at_ts, ends_at, ends_at_ts, priority, priority_ts, kind, kind_ts, is_appointment, is_appointment_ts, provider, provider_ts, driver, driver_ts, prep_notes, prep_notes_ts, document_ids, document_ids_ts, auto_shifted, auto_shifted_ts, deleted, deleted_ts, row_version`

const selectEventForUpdate = `
SELECT ` + calendarEventCols + `
FROM calendar_events WHERE id = $1 FOR UPDATE`

const upsertEvent = `
INSERT INTO calendar_events (id, household_id, source, external_id, title, title_ts, starts_at, starts_at_ts, ends_at, ends_at_ts, priority, priority_ts, kind, kind_ts, is_appointment, is_appointment_ts, provider, provider_ts, driver, driver_ts, prep_notes, prep_notes_ts, document_ids, document_ids_ts, auto_shifted, auto_shifted_ts, deleted, deleted_ts, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, $19, $20, $21, $22, $23, $24, $25, $26, $27, $28, nextval('calendar_event_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    external_id = EXCLUDED.external_id,
    title = EXCLUDED.title, title_ts = EXCLUDED.title_ts,
    starts_at = EXCLUDED.starts_at, starts_at_ts = EXCLUDED.starts_at_ts,
    ends_at = EXCLUDED.ends_at, ends_at_ts = EXCLUDED.ends_at_ts,
    priority = EXCLUDED.priority, priority_ts = EXCLUDED.priority_ts,
    kind = EXCLUDED.kind, kind_ts = EXCLUDED.kind_ts,
    is_appointment = EXCLUDED.is_appointment, is_appointment_ts = EXCLUDED.is_appointment_ts,
    provider = EXCLUDED.provider, provider_ts = EXCLUDED.provider_ts,
    driver = EXCLUDED.driver, driver_ts = EXCLUDED.driver_ts,
    prep_notes = EXCLUDED.prep_notes, prep_notes_ts = EXCLUDED.prep_notes_ts,
    document_ids = EXCLUDED.document_ids, document_ids_ts = EXCLUDED.document_ids_ts,
    auto_shifted = EXCLUDED.auto_shifted, auto_shifted_ts = EXCLUDED.auto_shifted_ts,
    deleted = EXCLUDED.deleted, deleted_ts = EXCLUDED.deleted_ts,
    row_version = EXCLUDED.row_version`

const selectEventsSinceSQL = `
SELECT ` + calendarEventCols + `
FROM calendar_events WHERE row_version > $1 ORDER BY row_version`

// ErrReadOnlySource is returned when a client tries to write a source='google'
// calendar event. Google rows are server-owned (populated by the B2 poller).
var ErrReadOnlySource = errors.New("calendar event source is read-only")

// SyncResult carries the grocery items returned by one item sync round-trip.
type SyncResult struct {
	Cursor int64
	Items  []Item
}

// Sync applies item mutations under the caller's household in one tx (per-field
// LWW merge against locked stored rows), then returns every household item with
// row_version > since. Cursor is the max row_version returned, or since if
// nothing changed (an idempotent replay leaves the cursor unmoved).
func (s *Store) Sync(ctx context.Context, householdID string, since int64, muts []Item) (SyncResult, error) {
	res := SyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		for _, m := range muts {
			stored, found, err := lockItem(ctx, tx, m.ID)
			if err != nil {
				return err
			}

			var next Item
			if !found {
				next = m
			} else {
				merged, changed := mergeItem(stored, m)
				if !changed {
					continue
				}
				next = merged
			}

			if _, err := tx.Exec(ctx, upsertItem,
				next.ID, householdID, next.Name, next.NameTs, next.Checked, next.CheckedTs,
				next.Quantity, next.QuantityTs, next.Deleted, next.DeletedTs,
			); err != nil {
				return err
			}
		}

		rows, err := tx.Query(ctx, selectSince, since)
		if err != nil {
			return err
		}
		defer rows.Close()

		for rows.Next() {
			var it Item
			if err := rows.Scan(
				&it.ID, &it.Name, &it.NameTs, &it.Checked, &it.CheckedTs,
				&it.Quantity, &it.QuantityTs, &it.Deleted, &it.DeletedTs, &it.RowVersion,
			); err != nil {
				return err
			}
			res.Items = append(res.Items, it)
			if it.RowVersion > res.Cursor {
				res.Cursor = it.RowVersion
			}
		}
		return rows.Err()
	})
	if err != nil {
		return SyncResult{Cursor: since}, err
	}

	return res, nil
}

// CalendarSyncResult carries the calendar events returned by one calendar sync
// round-trip. Its cursor tracks the calendar_event_row_version_seq sequence,
// independent of the item Sync cursor.
type CalendarSyncResult struct {
	Cursor int64
	Events []CalendarEvent
}

// SyncCalendar applies calendar-event mutations under the caller's household in
// one tx (per-field LWW merge), then returns every household event with
// row_version > since. A client write to a source='google' event fails the whole
// round-trip with ErrReadOnlySource (google rows are server-owned).
func (s *Store) SyncCalendar(ctx context.Context, householdID string, since int64, muts []CalendarEvent) (CalendarSyncResult, error) {
	res := CalendarSyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyEventMutations(ctx, tx, householdID, muts); err != nil {
			return err
		}

		events, maxVer, err := selectEventsSince(ctx, tx, since)
		if err != nil {
			return err
		}
		res.Events = events
		if maxVer > res.Cursor {
			res.Cursor = maxVer
		}
		return nil
	})
	if err != nil {
		return CalendarSyncResult{Cursor: since}, err
	}

	return res, nil
}

func lockItem(ctx context.Context, tx pgx.Tx, id string) (Item, bool, error) {
	var it Item
	err := tx.QueryRow(ctx, selectItemForUpdate, id).Scan(
		&it.ID, &it.Name, &it.NameTs, &it.Checked, &it.CheckedTs,
		&it.Quantity, &it.QuantityTs, &it.Deleted, &it.DeletedTs, &it.RowVersion,
	)
	if errors.Is(err, pgx.ErrNoRows) {
		return Item{}, false, nil
	}
	if err != nil {
		return Item{}, false, err
	}
	return it, true, nil
}

func applyEventMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []CalendarEvent) error {
	for _, m := range muts {
		m.DocumentIDs = normalizeDocumentIDs(m.DocumentIDs)
		stored, found, err := lockEvent(ctx, tx, m.ID)
		if err != nil {
			return err
		}

		var next CalendarEvent
		if !found {
			if m.Source == "google" {
				return ErrReadOnlySource
			}
			next = m
			if next.Source == "" {
				next.Source = "native"
			}
		} else {
			if stored.Source == "google" {
				return ErrReadOnlySource
			}
			merged, changed := mergeCalendarEvent(stored, m)
			if !changed {
				continue
			}
			next = merged
		}

		if _, err := tx.Exec(ctx, upsertEvent,
			next.ID, householdID, next.Source, nullableText(next.ExternalID),
			next.Title, next.TitleTs, next.StartsAt, next.StartsAtTs,
			next.EndsAt, next.EndsAtTs, next.Priority, next.PriorityTs,
			next.Kind, next.KindTs, next.IsAppointment, next.IsAppointmentTs,
			next.Provider, next.ProviderTs, next.Driver, next.DriverTs,
			next.PrepNotes, next.PrepNotesTs, next.DocumentIDs, next.DocumentIDsTs, next.AutoShifted, next.AutoShiftedTs,
			next.Deleted, next.DeletedTs,
		); err != nil {
			return err
		}
	}
	return nil
}

func lockEvent(ctx context.Context, tx pgx.Tx, id string) (CalendarEvent, bool, error) {
	ev, err := scanEvent(tx.QueryRow(ctx, selectEventForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return CalendarEvent{}, false, nil
	}
	if err != nil {
		return CalendarEvent{}, false, err
	}
	return ev, true, nil
}

func selectEventsSince(ctx context.Context, tx pgx.Tx, since int64) ([]CalendarEvent, int64, error) {
	rows, err := tx.Query(ctx, selectEventsSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var events []CalendarEvent
	var maxVer int64
	for rows.Next() {
		ev, err := scanEvent(rows)
		if err != nil {
			return nil, 0, err
		}
		events = append(events, ev)
		if ev.RowVersion > maxVer {
			maxVer = ev.RowVersion
		}
	}
	return events, maxVer, rows.Err()
}

type scanner interface {
	Scan(dest ...any) error
}

func scanEvent(row scanner) (CalendarEvent, error) {
	var ev CalendarEvent
	var externalID *string
	err := row.Scan(
		&ev.ID, &ev.Source, &externalID, &ev.Title, &ev.TitleTs,
		&ev.StartsAt, &ev.StartsAtTs, &ev.EndsAt, &ev.EndsAtTs,
		&ev.Priority, &ev.PriorityTs, &ev.Kind, &ev.KindTs,
		&ev.IsAppointment, &ev.IsAppointmentTs, &ev.Provider, &ev.ProviderTs,
		&ev.Driver, &ev.DriverTs, &ev.PrepNotes, &ev.PrepNotesTs,
		&ev.DocumentIDs, &ev.DocumentIDsTs,
		&ev.AutoShifted, &ev.AutoShiftedTs, &ev.Deleted, &ev.DeletedTs, &ev.RowVersion,
	)
	if err != nil {
		return CalendarEvent{}, err
	}
	if externalID != nil {
		ev.ExternalID = *externalID
	}
	return ev, nil
}

func nullableText(s string) *string {
	if s == "" {
		return nil
	}
	return &s
}
