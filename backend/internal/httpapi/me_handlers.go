package httpapi

import "net/http"

// handleMe tells the client who it is signed in as, so it can hide controls
// the server would reject (for example kid approval).
func (s *Server) handleMe(w http.ResponseWriter, r *http.Request) {
	p, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]string{
		"user_id":      p.UserID,
		"household_id": p.HouseholdID,
		"role":         p.Role,
	})
}
