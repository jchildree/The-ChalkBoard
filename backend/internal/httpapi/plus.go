package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/auth"
)

// isPlus reports whether the household has an active Plus plan.
func (s *Server) isPlus(r *http.Request, p auth.Principal) (bool, error) {
	ent, err := s.currentEntitlement(r.Context(), p.HouseholdID)
	if err != nil {
		return false, err
	}
	return ent.Plan == "plus" && ent.Status == "active", nil
}

// requirePlus writes a 403 or 500 and returns false unless the household is
// on an active Plus plan.
func (s *Server) requirePlus(w http.ResponseWriter, r *http.Request, p auth.Principal) bool {
	plus, err := s.isPlus(r, p)
	if err != nil {
		log.Printf("entitlement check: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return false
	}
	if !plus {
		writeJSON(w, http.StatusForbidden, map[string]string{"error": "plus subscription required"})
		return false
	}
	return true
}
