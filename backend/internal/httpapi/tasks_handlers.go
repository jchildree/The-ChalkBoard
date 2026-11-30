package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/tasks"
)

type tasksSyncRequest struct {
	Since     int64        `json:"since"`
	Mutations []tasks.Task `json:"mutations"`
}

type tasksSyncResponse struct {
	Cursor int64        `json:"cursor"`
	Tasks  []tasks.Task `json:"tasks"`
}

func (s *Server) handleTasksSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req tasksSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Mutations) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	kidID := ""
	if principal.Role == "kid" {
		kidID = principal.UserID
	}
	res, err := s.tasks.SyncTasks(r.Context(), principal.HouseholdID, req.Since, req.Mutations, kidID)
	if err != nil {
		log.Printf("tasks sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := tasksSyncResponse{Cursor: res.Cursor, Tasks: res.Tasks}
	if resp.Tasks == nil {
		resp.Tasks = []tasks.Task{}
	}
	writeJSON(w, http.StatusOK, resp)
}
