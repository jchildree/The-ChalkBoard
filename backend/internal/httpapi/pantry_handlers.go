package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/pantry"
)

type pantrySyncRequest struct {
	Since     int64         `json:"since"`
	Mutations []pantry.Item `json:"mutations"`
}

type pantrySyncResponse struct {
	Cursor int64         `json:"cursor"`
	Items  []pantry.Item `json:"items"`
}

func (s *Server) handlePantrySync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req pantrySyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Mutations) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	res, err := s.pantry.SyncItems(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		log.Printf("pantry sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := pantrySyncResponse{Cursor: res.Cursor, Items: res.Items}
	if resp.Items == nil {
		resp.Items = []pantry.Item{}
	}
	writeJSON(w, http.StatusOK, resp)
}
