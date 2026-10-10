package httpapi

import (
	"log"
	"net/http"
	"strconv"
	"time"

	"github.com/chalkboard/api/internal/mealplan"
	"github.com/chalkboard/api/internal/shopping"
)

type mealPlanSyncRequest struct {
	Since     int64            `json:"since"`
	Mutations []mealplan.Entry `json:"mutations"`
}

type mealPlanSyncResponse struct {
	Cursor  int64            `json:"cursor"`
	Entries []mealplan.Entry `json:"entries"`
}

type mealPlanShoppingListRequest struct {
	StartDate string `json:"startDate"`
	EndDate   string `json:"endDate"`
}

func (s *Server) handleMealPlanSyncGet(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	since, _ := strconv.ParseInt(r.URL.Query().Get("cursor"), 10, 64)

	res, err := s.mealPlan.Sync(r.Context(), principal.HouseholdID, since, nil)
	if err != nil {
		log.Printf("meal-plan sync get: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := mealPlanSyncResponse{Cursor: res.Cursor, Entries: res.Entries}
	if resp.Entries == nil {
		resp.Entries = []mealplan.Entry{}
	}
	writeJSON(w, http.StatusOK, resp)
}

func (s *Server) handleMealPlanSyncPost(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req mealPlanSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Mutations) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	res, err := s.mealPlan.Sync(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		log.Printf("meal-plan sync post: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := mealPlanSyncResponse{Cursor: res.Cursor, Entries: res.Entries}
	if resp.Entries == nil {
		resp.Entries = []mealplan.Entry{}
	}
	writeJSON(w, http.StatusOK, resp)
}

func (s *Server) handleMealPlanShoppingList(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req mealPlanShoppingListRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if req.StartDate == "" || req.EndDate == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "startDate and endDate are required"})
		return
	}
	if !isISODate(req.StartDate) || !isISODate(req.EndDate) {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "startDate and endDate must be YYYY-MM-DD"})
		return
	}

	confText, err := s.shopping.GetAisleConf(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("meal-plan shopping-list load aisles: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	result, err := s.mealPlan.ShoppingList(r.Context(), principal.HouseholdID, req.StartDate, req.EndDate, shopping.ParseAisleConf(confText))
	if err != nil {
		log.Printf("meal-plan shopping-list: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, result)
}

// isISODate reports whether v is a calendar date in YYYY-MM-DD form.
func isISODate(v string) bool {
	_, err := time.Parse(time.DateOnly, v)
	return err == nil
}
