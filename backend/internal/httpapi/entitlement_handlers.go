package httpapi

import (
	"log"
	"net/http"
	"time"
)

type verifyPurchaseRequest struct {
	Plan          string `json:"plan"`
	PurchaseToken string `json:"purchase_token"`
}

func (s *Server) handleEntitlementGet(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	ent, err := s.entitlement.Get(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("entitlement get: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, ent)
}

func (s *Server) handleEntitlementVerify(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	var req verifyPurchaseRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if req.Plan == "" || req.PurchaseToken == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "plan and purchase_token are required"})
		return
	}

	// ponytail: trust the client token; wire real Play Developer API
	// verification when the device purchase flow ships (unbuildable on this box).
	ent, err := s.entitlement.Set(r.Context(), principal.HouseholdID, req.Plan, "active", time.Now().UnixMilli())
	if err != nil {
		log.Printf("entitlement verify: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, ent)
}
