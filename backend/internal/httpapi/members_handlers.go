package httpapi

import (
	"errors"
	"log"
	"net/http"
	"strings"

	"github.com/chalkboard/api/internal/auth"
	"github.com/go-chi/chi/v5"
)

func (s *Server) handleListMembers(w http.ResponseWriter, r *http.Request) {
	p, _ := PrincipalFrom(r.Context())
	members, err := s.store.ListMembers(r.Context(), p.HouseholdID)
	if err != nil {
		log.Printf("list members: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"members": members})
}

type setRoleRequest struct {
	Role string `json:"role"`
}

func (s *Server) handleSetMemberRole(w http.ResponseWriter, r *http.Request) {
	p, _ := PrincipalFrom(r.Context())
	var req setRoleRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	role := strings.TrimSpace(req.Role)
	if role != "admin" && role != "adult" && role != "kid" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid role"})
		return
	}
	memberResult(w, s.store.SetMemberRole(r.Context(), p.HouseholdID, chi.URLParam(r, "id"), role))
}

func (s *Server) handleRemoveMember(w http.ResponseWriter, r *http.Request) {
	p, _ := PrincipalFrom(r.Context())
	memberResult(w, s.store.RemoveMember(r.Context(), p.HouseholdID, chi.URLParam(r, "id")))
}

func memberResult(w http.ResponseWriter, err error) {
	switch {
	case err == nil:
		w.WriteHeader(http.StatusNoContent)
	case errors.Is(err, auth.ErrLastAdmin):
		writeJSON(w, http.StatusConflict, map[string]string{"error": "the household needs at least one admin"})
	case errors.Is(err, auth.ErrNotFound):
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "not found"})
	default:
		log.Printf("member change: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
	}
}

func (s *Server) handleListInvites(w http.ResponseWriter, r *http.Request) {
	p, _ := PrincipalFrom(r.Context())
	invites, err := s.store.ListInvites(r.Context(), p.HouseholdID)
	if err != nil {
		log.Printf("list invites: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"invites": invites})
}

func (s *Server) handleRevokeInvite(w http.ResponseWriter, r *http.Request) {
	p, _ := PrincipalFrom(r.Context())
	memberResult(w, s.store.RevokeInvite(r.Context(), p.HouseholdID, chi.URLParam(r, "id")))
}

type setNameRequest struct {
	Name string `json:"display_name"`
}

// handleSetMemberName lets an admin fix a name entered wrongly at signup, their own or anyone's.
func (s *Server) handleSetMemberName(w http.ResponseWriter, r *http.Request) {
	p, _ := PrincipalFrom(r.Context())
	var req setNameRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	name := strings.TrimSpace(req.Name)
	if name == "" || len(name) > maxFieldLen {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "name is required"})
		return
	}
	memberResult(w, s.store.SetMemberName(r.Context(), p.HouseholdID, chi.URLParam(r, "id"), name))
}
