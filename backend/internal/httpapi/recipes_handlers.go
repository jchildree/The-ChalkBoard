package httpapi

import (
	"errors"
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

	plus, err := s.isPlus(r, principal)
	if err != nil {
		log.Printf("import recipe entitlement: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	var cc recipes.ChalkyClient
	if plus && s.chalkyEnabled() {
		cc = s.chalky
	}

	imported, err := recipes.ImportFromURL(r.Context(), req.CookSource, cc)
	if err != nil {
		if !plus && errors.Is(err, recipes.ErrNoStructuredData) {
			writeJSON(w, http.StatusForbidden, map[string]string{"error": "plus subscription required"})
			return
		}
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

type communityListResponse struct {
	Recipes    []recipes.Recipe `json:"recipes"`
	NextCursor string           `json:"next_cursor"`
}

func (s *Server) handleListCommunity(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	if !s.requirePlus(w, r, principal) {
		return
	}

	q := r.URL.Query()
	search := q.Get("q")
	cuisine := q.Get("cuisine")
	protein := q.Get("protein")
	dietary := q.Get("dietary")
	cursor := q.Get("cursor")
	limit := 20

	list, nextCursor, err := s.recipes.ListCommunity(r.Context(), principal.HouseholdID, search, cuisine, protein, dietary, cursor, limit)
	if err != nil {
		log.Printf("list community: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	if list == nil {
		list = []recipes.Recipe{}
	}
	writeJSON(w, http.StatusOK, communityListResponse{Recipes: list, NextCursor: nextCursor})
}

type publishCommunityRequest struct {
	RecipeID string `json:"recipe_id"`
}

func (s *Server) handlePublishCommunity(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	if !s.requirePlus(w, r, principal) {
		return
	}

	var req publishCommunityRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if req.RecipeID == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "recipe_id is required"})
		return
	}

	rc, err := s.recipes.PublishCommunity(r.Context(), principal.HouseholdID, req.RecipeID)
	if errors.Is(err, recipes.ErrUnchangedBuiltin) {
		writeJSON(w, http.StatusConflict, map[string]string{"error": err.Error()})
		return
	}
	if err != nil {
		msg := err.Error()
		switch msg {
		case "not found":
			writeJSON(w, http.StatusNotFound, map[string]string{"error": msg})
		case "already community", "recipe must have at least one ingredient", "recipe must have a title":
			writeJSON(w, http.StatusUnprocessableEntity, map[string]string{"error": msg})
		default:
			log.Printf("publish community: %v", err)
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		}
		return
	}
	writeJSON(w, http.StatusOK, rc)
}

type flagResponse struct {
	HiddenGlobally bool `json:"hidden_globally"`
}

func (s *Server) handleFlagCommunity(w http.ResponseWriter, r *http.Request) {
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

	hidden, err := s.recipes.FlagCommunity(r.Context(), principal.HouseholdID, id)
	if err != nil {
		log.Printf("flag community: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, flagResponse{HiddenGlobally: hidden})
}

func (s *Server) handleCloneRecipe(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	if !s.requirePlus(w, r, principal) {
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

	// Block adding the same dish twice unless the caller insists with ?force=true.
	if r.URL.Query().Get("force") != "true" {
		mine, err := s.recipes.ListHousehold(r.Context(), principal.HouseholdID)
		if err != nil {
			log.Printf("clone recipe dedup: %v", err)
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
			return
		}
		parsed, _ := recipes.Parse(src.CookSource)
		names := make([]string, len(parsed.Ingredients))
		for i, ing := range parsed.Ingredients {
			names[i] = ing.Name
		}
		if dup, ok := recipes.FindStrictDuplicate(src.Title, names, mine); ok {
			writeJSON(w, http.StatusConflict, map[string]any{"error": "already in your cookbook", "duplicate": dup})
			return
		}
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
