package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/pricing"
)

type recordPricesRequest struct {
	Observations []pricing.Observation `json:"observations"`
}

type typicalPricesResponse struct {
	Prices []pricing.Typical `json:"prices"`
}

func (s *Server) handlePricesRecord(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	var req recordPricesRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Observations) > maxObservations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many observations"})
		return
	}
	if err := s.pricing.Record(r.Context(), principal.HouseholdID, req.Observations); err != nil {
		log.Printf("prices record: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	w.WriteHeader(http.StatusNoContent)
}

func (s *Server) handlePricesList(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	prices, err := s.pricing.Typical(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("prices list: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	if prices == nil {
		prices = []pricing.Typical{}
	}
	writeJSON(w, http.StatusOK, typicalPricesResponse{Prices: prices})
}
