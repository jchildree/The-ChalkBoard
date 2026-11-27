package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/workouts"
)

type workoutsSyncRequest struct {
	Since     int64              `json:"since"`
	Mutations []workouts.Workout `json:"mutations"`
}

type workoutsSyncResponse struct {
	Cursor   int64              `json:"cursor"`
	Workouts []workouts.Workout `json:"workouts"`
}

func (s *Server) handleWorkoutsSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req workoutsSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Mutations) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	res, err := s.workouts.SyncWorkouts(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		log.Printf("workouts sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := workoutsSyncResponse{Cursor: res.Cursor, Workouts: res.Workouts}
	if resp.Workouts == nil {
		resp.Workouts = []workouts.Workout{}
	}
	writeJSON(w, http.StatusOK, resp)
}
