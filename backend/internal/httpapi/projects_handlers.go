package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/projects"
)

type projectsSyncRequest struct {
	Since    int64                        `json:"since"`
	Projects []projects.Project           `json:"projects"`
	Steps    []projects.ProjectStep       `json:"steps"`
	Supplies []projects.ProjectSupplyItem `json:"supplies"`
}

type projectsSyncResponse struct {
	Cursor   int64                        `json:"cursor"`
	Projects []projects.Project           `json:"projects"`
	Steps    []projects.ProjectStep       `json:"steps"`
	Supplies []projects.ProjectSupplyItem `json:"supplies"`
}

func (s *Server) handleProjectsSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req projectsSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Projects) > maxMutations || len(req.Steps) > maxMutations || len(req.Supplies) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	res, err := s.projects.SyncProjects(r.Context(), principal.HouseholdID, req.Since, req.Projects, req.Steps, req.Supplies)
	if err != nil {
		log.Printf("projects sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := projectsSyncResponse{
		Cursor:   res.Cursor,
		Projects: res.Projects,
		Steps:    res.Steps,
		Supplies: res.Supplies,
	}
	if resp.Projects == nil {
		resp.Projects = []projects.Project{}
	}
	if resp.Steps == nil {
		resp.Steps = []projects.ProjectStep{}
	}
	if resp.Supplies == nil {
		resp.Supplies = []projects.ProjectSupplyItem{}
	}
	writeJSON(w, http.StatusOK, resp)
}
