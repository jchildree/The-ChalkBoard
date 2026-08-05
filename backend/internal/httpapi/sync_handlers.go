package httpapi

import (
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

	cursor, items, err := s.sync.Sync(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		log.Printf("sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	if items == nil {
		items = []syncengine.Item{}
	}
	writeJSON(w, http.StatusOK, syncResponse{Cursor: cursor, Items: items})
}
