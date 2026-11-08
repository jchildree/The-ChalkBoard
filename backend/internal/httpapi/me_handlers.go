package httpapi

import (
	"log"
	"net/http"
)

// handleMe tells the client who it is signed in as, so it can hide controls
// the server would reject (for example kid approval).
func (s *Server) handleMe(w http.ResponseWriter, r *http.Request) {
	p, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	name, err := s.store.DisplayName(r.Context(), p.HouseholdID, p.UserID)
	if err != nil {
		log.Printf("me: %v", err)
		name = ""
	}
	writeJSON(w, http.StatusOK, map[string]string{
		"user_id":      p.UserID,
		"household_id": p.HouseholdID,
		"role":         p.Role,
		"display_name": name,
	})
}
