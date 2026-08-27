package httpapi

import (
	"log"
	"net/http"
	"time"

	"github.com/go-chi/chi/v5"
	"github.com/google/uuid"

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

type dedupCheckRequest struct {
	Title       string   `json:"title"`
	Ingredients []string `json:"ingredients"`
}

type dedupCheckResponse struct {
	Candidates []recipes.DedupCandidate `json:"candidates"`
}

func (s *Server) handleDedupCheck(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req dedupCheckRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if req.Title == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "title is required"})
		return
	}

	existing, err := s.recipes.ListHousehold(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("dedup-check list: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	candidates := recipes.FindDuplicates(req.Title, req.Ingredients, existing)
	if candidates == nil {
		candidates = []recipes.DedupCandidate{}
	}
	writeJSON(w, http.StatusOK, dedupCheckResponse{Candidates: candidates})
}

type importRecipeRequest struct {
	CookSource string `json:"cookSource"`
}

type importRecipeResponse struct {
	Recipe     *recipes.ImportedRecipe  `json:"recipe"`
	Duplicates []recipes.DedupCandidate `json:"duplicates"`
}

func (s *Server) handleImportRecipe(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req importRecipeRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if req.CookSource == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "url is required"})
		return
	}

	var cc recipes.ChalkyClient
	if s.chalkyEnabled() {
		cc = s.chalky
	}

	imported, err := recipes.ImportFromURL(r.Context(), req.CookSource, cc)
	if err != nil {
		log.Printf("import recipe: %v", err)
		writeJSON(w, http.StatusUnprocessableEntity, map[string]string{"error": err.Error()})
		return
	}

	existing, err := s.recipes.ListHousehold(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("import recipe list: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	dups := recipes.FindDuplicates(imported.Title, imported.Ingredients, existing)
	if dups == nil {
		dups = []recipes.DedupCandidate{}
	}
	writeJSON(w, http.StatusOK, importRecipeResponse{Recipe: imported, Duplicates: dups})
}

func (s *Server) handleExportPDF(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	pdfBytes, err := recipes.ExportPDF(r.Context(), principal.HouseholdID, s.recipes)
	if err != nil {
		log.Printf("export pdf: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	w.Header().Set("Content-Type", "application/pdf")
	w.Header().Set("Content-Disposition", `attachment; filename="cookbook.pdf"`)
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write(pdfBytes)
}

func (s *Server) handleCloneRecipe(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	id := chi.URLParam(r, "id")
	if id == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "id is required"})
		return
	}

	src, found, err := s.recipes.GetCommunity(r.Context(), principal.HouseholdID, id)
	if err != nil {
		log.Printf("clone recipe get: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	if !found {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "not found"})
		return
	}

	newID := uuid.New().String()
	nowTs := time.Now().UnixMilli()

	cloned, err := s.recipes.CloneRecipe(r.Context(), principal.HouseholdID, src, newID, nowTs)
	if err != nil {
		log.Printf("clone recipe insert: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	p, _ := recipes.Parse(cloned.CookSource)
	cloned.Parsed = &p
	writeJSON(w, http.StatusCreated, cloned)
}
