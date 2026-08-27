package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/recipes"
)

type recipesSyncRequest struct {
	Since     int64            `json:"since"`
	Mutations []recipes.Recipe `json:"mutations"`
}

type recipesSyncResponse struct {
	Cursor  int64            `json:"cursor"`
	Recipes []recipes.Recipe `json:"recipes"`
}

func (s *Server) handleRecipesSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req recipesSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Mutations) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	res, err := s.recipes.SyncRecipes(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		log.Printf("recipes sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := recipesSyncResponse{
		Cursor:  res.Cursor,
		Recipes: res.Recipes,
	}
	if resp.Recipes == nil {
		resp.Recipes = []recipes.Recipe{}
	}
	writeJSON(w, http.StatusOK, resp)
}
