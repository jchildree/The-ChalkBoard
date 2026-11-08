package httpapi

import (
	"errors"
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/requests"
)

type requestsSyncRequest struct {
	Since     int64              `json:"since"`
	Mutations []requests.Request `json:"mutations"`
}

type requestsSyncResponse struct {
	Cursor   int64              `json:"cursor"`
	Requests []requests.Request `json:"requests"`
}

func (s *Server) handleRequestsSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req requestsSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Mutations) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	res, err := s.requests.SyncRequests(r.Context(), principal.HouseholdID, principal.Role, req.Since, req.Mutations)
	if errors.Is(err, requests.ErrKidCannotDecide) {
		writeJSON(w, http.StatusForbidden, map[string]string{"error": "only adults can approve or decline requests"})
		return
	}
	if err != nil {
		log.Printf("requests sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := requestsSyncResponse{Cursor: res.Cursor, Requests: res.Requests}
	if resp.Requests == nil {
		resp.Requests = []requests.Request{}
	}
	writeJSON(w, http.StatusOK, resp)
}
