package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/healthlogs"
)

type healthLogsSyncRequest struct {
	SinceWalks   int64               `json:"since_walks"`
	SinceWeights int64               `json:"since_weights"`
	Walks        []healthlogs.Walk   `json:"walks"`
	Weights      []healthlogs.Weight `json:"weights"`
}

type healthLogsSyncResponse struct {
	CursorWalks   int64               `json:"cursor_walks"`
	CursorWeights int64               `json:"cursor_weights"`
	Walks         []healthlogs.Walk   `json:"walks"`
	Weights       []healthlogs.Weight `json:"weights"`
}

func (s *Server) handleHealthLogsSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req healthLogsSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Walks) > maxMutations || len(req.Weights) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	res, err := s.healthLogs.Sync(r.Context(), principal.HouseholdID, req.SinceWalks, req.SinceWeights, req.Walks, req.Weights)
	if err != nil {
		log.Printf("health logs sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := healthLogsSyncResponse{
		CursorWalks:   res.CursorWalks,
		CursorWeights: res.CursorWeights,
		Walks:         res.Walks,
		Weights:       res.Weights,
	}
	if resp.Walks == nil {
		resp.Walks = []healthlogs.Walk{}
	}
	if resp.Weights == nil {
		resp.Weights = []healthlogs.Weight{}
	}
	writeJSON(w, http.StatusOK, resp)
}
