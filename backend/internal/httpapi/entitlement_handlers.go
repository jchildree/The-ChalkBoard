package httpapi

import (
	"context"
	"errors"
	"log"
	"net/http"
	"time"

	"github.com/chalkboard/api/internal/entitlement"
)

type verifyPurchaseRequest struct {
	PurchaseToken string `json:"purchase_token"`
}

func (s *Server) WithPlayVerifier(v entitlement.Verifier) *Server {
	s.playVerify = v
	return s
}

func planFor(p entitlement.Purchase, token string) entitlement.Entitlement {
	e := entitlement.Entitlement{Plan: "free", Status: "inactive", UpdatedTs: time.Now().UnixMilli(), ExpiresTs: p.ExpiresMs, Token: token}
	if p.Entitled {
		e.Plan, e.Status = entitlement.PlusProduct, "active"
	}
	return e
}

// currentEntitlement re-checks Google Play once a stored subscription passes its
// expiry, so renewals and cancellations reach every member without a webhook.
// A Play outage keeps the stored answer.
func (s *Server) currentEntitlement(ctx context.Context, householdID string) (entitlement.Entitlement, error) {
	ent, err := s.entitlement.Get(ctx, householdID)
	if err != nil || ent.Status != "active" || ent.ExpiresTs > time.Now().UnixMilli() {
		return ent, err
	}
	var p entitlement.Purchase
	if s.playVerify != nil && ent.Token != "" {
		var verr error
		if p, verr = s.playVerify(ctx, ent.Token); verr != nil && !errors.Is(verr, entitlement.ErrInvalid) {
			log.Printf("entitlement refresh: %v", verr)
			return ent, nil
		}
	}
	return s.entitlement.Set(ctx, householdID, planFor(p, ent.Token))
}

func (s *Server) handleEntitlementGet(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	ent, err := s.currentEntitlement(r.Context(), principal.HouseholdID)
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
	if req.PurchaseToken == "" || len(req.PurchaseToken) > 4096 {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "purchase_token is required"})
		return
	}
	if s.playVerify == nil {
		writeJSON(w, http.StatusServiceUnavailable, map[string]string{"error": "purchases are not available yet"})
		return
	}
	p, err := s.playVerify(r.Context(), req.PurchaseToken)
	if errors.Is(err, entitlement.ErrInvalid) {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "purchase not recognised"})
		return
	}
	if err != nil {
		log.Printf("entitlement verify: %v", err)
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "could not reach Google Play"})
		return
	}
	if !p.Entitled {
		writeJSON(w, http.StatusOK, planFor(p, ""))
		return
	}
	ent, err := s.entitlement.Set(r.Context(), principal.HouseholdID, planFor(p, req.PurchaseToken))
	if errors.Is(err, entitlement.ErrTokenInUse) {
		writeJSON(w, http.StatusConflict, map[string]string{"error": "this purchase is already used by another household"})
		return
	}
	if err != nil {
		log.Printf("entitlement verify: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, ent)
}
