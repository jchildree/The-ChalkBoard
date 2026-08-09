package httpapi

import (
	"errors"
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/syncengine"
)

type syncRequest struct {
	Since     int64             `json:"since"`
	Mutations []syncengine.Item `json:"mutations"`
}

type syncResponse struct {
	Cursor int64             `json:"cursor"`
	Items  []syncengine.Item `json:"items"`
}

func (s *Server) handleSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req syncRequest
	if !decodeJSON(w, r, &req) {
		return
	}

	res, err := s.sync.Sync(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		log.Printf("sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	items := res.Items
	if items == nil {
		items = []syncengine.Item{}
	}
	writeJSON(w, http.StatusOK, syncResponse{Cursor: res.Cursor, Items: items})
}

type calendarSyncRequest struct {
	Since     int64                      `json:"since"`
	Mutations []syncengine.CalendarEvent `json:"mutations"`
}

type calendarSyncResponse struct {
	Cursor int64                      `json:"cursor"`
	Events []syncengine.CalendarEvent `json:"events"`
}

func (s *Server) handleCalendarSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req calendarSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}

	res, err := s.sync.SyncCalendar(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		if errors.Is(err, syncengine.ErrReadOnlySource) {
			writeJSON(w, http.StatusConflict, map[string]string{"error": "calendar event source is read-only"})
			return
		}
		log.Printf("calendar sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	events := res.Events
	if events == nil {
		events = []syncengine.CalendarEvent{}
	}
	writeJSON(w, http.StatusOK, calendarSyncResponse{Cursor: res.Cursor, Events: events})
}
