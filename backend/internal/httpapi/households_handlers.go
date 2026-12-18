package httpapi

import (
	"errors"
	"log"
	"net/http"
	"strings"

	"github.com/jackc/pgx/v5"

	"github.com/chalkboard/api/internal/auth"
)

type householdJSON struct {
	HouseholdID string `json:"household_id"`
	Name        string `json:"name"`
	Role        string `json:"role"`
	Current     bool   `json:"current"`
}

func (s *Server) handleMyHouseholds(w http.ResponseWriter, r *http.Request) {
	p, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	list, err := s.store.Households(r.Context(), p.UserID)
	if err != nil {
		log.Printf("my households: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	out := make([]householdJSON, 0, len(list))
	for _, h := range list {
		out = append(out, householdJSON{h.HouseholdID, h.Name, h.Role, h.HouseholdID == p.HouseholdID})
	}
	writeJSON(w, http.StatusOK, map[string]any{"households": out})
}

type joinHouseholdRequest struct {
	Code string `json:"code"`
}

func (s *Server) handleJoinHousehold(w http.ResponseWriter, r *http.Request) {
	p, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	var req joinHouseholdRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	code := strings.TrimSpace(req.Code)
	if code == "" || len(code) > maxFieldLen {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invite code is required"})
		return
	}
	sess, err := s.store.JoinHousehold(r.Context(), p.UserID, code)
	if err != nil {
		if isUniqueViolation(err) {
			writeJSON(w, http.StatusConflict, map[string]string{"error": "already a member of that family"})
			return
		}
		if errors.Is(err, auth.ErrInvite) {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid or expired invite"})
			return
		}
		log.Printf("join household: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusCreated, sessionResponse{Token: sess.Token, UserID: sess.UserID, HouseholdID: sess.HouseholdID})
}

type switchHouseholdRequest struct {
	HouseholdID string `json:"household_id"`
}

func (s *Server) handleSwitchHousehold(w http.ResponseWriter, r *http.Request) {
	p, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	var req switchHouseholdRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	token, _ := strings.CutPrefix(r.Header.Get("Authorization"), "Bearer ")
	sess, err := s.store.SwitchHousehold(r.Context(), p, token, req.HouseholdID)
	if errors.Is(err, pgx.ErrNoRows) {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "not a member of that family"})
		return
	}
	if err != nil {
		log.Printf("switch household: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, sessionResponse{Token: sess.Token, UserID: sess.UserID, HouseholdID: sess.HouseholdID})
}

type renameHouseholdRequest struct {
	Name string `json:"name"`
}

// handleRenameHousehold lets an admin fix a family name that was mistyped at signup.
func (s *Server) handleRenameHousehold(w http.ResponseWriter, r *http.Request) {
	p, _ := PrincipalFrom(r.Context())
	var req renameHouseholdRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	name := strings.TrimSpace(req.Name)
	if name == "" || len(name) > maxFieldLen {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "family name is required"})
		return
	}
	memberResult(w, s.store.RenameHousehold(r.Context(), p.HouseholdID, name))
}
