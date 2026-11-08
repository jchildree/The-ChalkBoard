package httpapi

import (
	"log"
	"net/http"
	"strings"

	"github.com/chalkboard/api/internal/shopping"
)

type inlineSource struct {
	CookSource string  `json:"cook_source"`
	Scale      float64 `json:"scale"`
}

type shoppingAggregateRequest struct {
	RecipeIDs []string       `json:"recipe_ids"`
	Inline    []inlineSource `json:"inline"`
	Scale     float64        `json:"scale"`
}

func (s *Server) handleShoppingAggregate(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req shoppingAggregateRequest
	if !decodeJSON(w, r, &req) {
		return
	}

	sources := make([]shopping.Source, 0, len(req.RecipeIDs)+len(req.Inline))
	if len(req.RecipeIDs) > 0 {
		bySrc, err := s.shopping.CookSourcesByID(r.Context(), principal.HouseholdID, req.RecipeIDs)
		if err != nil {
			log.Printf("shopping aggregate load recipes: %v", err)
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
			return
		}
		for _, id := range req.RecipeIDs {
			if src, ok := bySrc[id]; ok {
				sources = append(sources, shopping.Source{CookSource: src, Scale: 1})
			}
		}
	}
	for _, in := range req.Inline {
		sources = append(sources, shopping.Source{CookSource: in.CookSource, Scale: in.Scale})
	}

	confText, err := s.shopping.GetAisleConf(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("shopping aggregate load aisles: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	result := shopping.Aggregate(sources, req.Scale, shopping.ParseAisleConf(confText))
	writeJSON(w, http.StatusOK, result)
}

type aislesResponse struct {
	Conf string `json:"conf"`
}

type aislesRequest struct {
	Conf string `json:"conf"`
}

func (s *Server) handleGetAisles(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	conf, err := s.shopping.GetAisleConf(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("get aisles: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, aislesResponse{Conf: conf})
}

type learnAisleRequest struct {
	Name  string `json:"name"`
	Aisle string `json:"aisle"`
}

func (s *Server) handleLearnAisle(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	var req learnAisleRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	name, aisle := strings.TrimSpace(req.Name), strings.TrimSpace(req.Aisle)
	if name == "" || aisle == "" || len(name) > 100 || len(aisle) > 40 ||
		strings.ContainsAny(name+aisle, "[]\n\r#") {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid name or aisle"})
		return
	}
	if err := s.shopping.LearnAisle(r.Context(), principal.HouseholdID, name, aisle); err != nil {
		log.Printf("learn aisle: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]string{"status": "ok"})
}

func (s *Server) handlePutAisles(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	var req aislesRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if err := s.shopping.SetAisleConf(r.Context(), principal.HouseholdID, req.Conf); err != nil {
		log.Printf("put aisles: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, aislesResponse{Conf: req.Conf})
}
