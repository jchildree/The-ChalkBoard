package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/prefs"
)

func (s *Server) handleAllergensSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req prefs.Allergens
	if !decodeJSON(w, r, &req) {
		return
	}

	winner, err := s.prefs.SyncAllergens(r.Context(), principal.HouseholdID, req)
	if err != nil {
		log.Printf("allergens sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusOK, winner)
}
