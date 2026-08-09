package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/health"
)

type healthStepsRequest struct {
	Day        string `json:"day"`
	Steps      int    `json:"steps"`
	ActiveKcal int    `json:"active_kcal"`
	ActiveMin  int    `json:"active_min"`
	UpdatedAt  int64  `json:"updated_at"`
}

type healthStepsListResponse struct {
	Logs []health.HealthLog `json:"logs"`
}

func (s *Server) handleHealthStepsUpsert(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req healthStepsRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if req.Day == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "day is required"})
		return
	}

	log, err := s.health.UpsertSteps(r.Context(), principal.HouseholdID, principal.UserID, req.Day, req.Steps, req.ActiveKcal, req.ActiveMin, req.UpdatedAt)
	if err != nil {
		writeHealthError(w, err)
		return
	}
	writeJSON(w, http.StatusOK, log)
}

func (s *Server) handleHealthStepsList(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	since := r.URL.Query().Get("since")
	if since == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "since is required"})
		return
	}

	logs, err := s.health.ListSince(r.Context(), principal.HouseholdID, since)
	if err != nil {
		writeHealthError(w, err)
		return
	}
	if logs == nil {
		logs = []health.HealthLog{}
	}
	writeJSON(w, http.StatusOK, healthStepsListResponse{Logs: logs})
}

func writeHealthError(w http.ResponseWriter, err error) {
	log.Printf("health: %v", err)
	writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
}
