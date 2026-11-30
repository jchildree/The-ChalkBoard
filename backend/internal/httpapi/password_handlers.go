package httpapi

import (
	"context"
	"errors"
	"fmt"
	"log"
	"net/http"
	"strings"
	"time"

	"github.com/go-chi/chi/v5"

	"github.com/chalkboard/api/internal/auth"
)

// bcrypt rejects anything longer.
const maxPasswordLen = 72

func passwordOK(p string) bool { return len(p) >= minPasswordLen && len(p) <= maxPasswordLen }

type forgotPasswordRequest struct {
	Email string `json:"email"`
}

type resetPasswordRequest struct {
	Email    string `json:"email"`
	Code     string `json:"code"`
	Password string `json:"password"`
}

type setPasswordRequest struct {
	Password string `json:"password"`
}

// ResetMailer sends one plain-text email.
type ResetMailer func(to, subject, body string) error

// WithPasswordReset turns on emailed reset codes.
func (s *Server) WithPasswordReset(send ResetMailer) *Server {
	s.resetMail = send
	return s
}

// handleForgotPassword answers the same way whether or not the account exists.
func (s *Server) handleForgotPassword(w http.ResponseWriter, r *http.Request) {
	var req forgotPasswordRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	email := strings.TrimSpace(req.Email)
	if !strings.Contains(email, "@") || len(email) > maxFieldLen || strings.HasSuffix(strings.ToLower(email), auth.KidSuffix) {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "a valid email is required"})
		return
	}
	if s.resetMail == nil {
		writeJSON(w, http.StatusServiceUnavailable, map[string]string{"error": "email is not set up"})
		return
	}
	// In the background so response time does not reveal whether the account exists.
	go s.sendResetCode(email)
	w.WriteHeader(http.StatusAccepted)
}

func (s *Server) sendResetCode(email string) {
	ctx, cancel := context.WithTimeout(context.Background(), 30*time.Second)
	defer cancel()
	code, err := s.store.StartPasswordReset(ctx, email)
	if err != nil {
		log.Printf("password reset: %v", err)
		return
	}
	if code == "" {
		return
	}
	body := fmt.Sprintf("Your Chalkboard password reset code is %s\n\nIt works for %d minutes. "+
		"If you did not ask for it, ignore this email; your password has not changed.\n", code, auth.ResetCodeMinutes)
	if err := s.resetMail(email, "Your Chalkboard reset code", body); err != nil {
		log.Printf("password reset email: %v", err)
	}
}

func (s *Server) handleResetPassword(w http.ResponseWriter, r *http.Request) {
	var req resetPasswordRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if !passwordOK(req.Password) {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "password must be 8 to 72 characters"})
		return
	}
	err := s.store.ResetPassword(r.Context(), strings.TrimSpace(req.Email), strings.TrimSpace(req.Code), req.Password)
	switch {
	case errors.Is(err, auth.ErrBadResetCode):
		// 400, not 401: the app treats 401 as a dead session.
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "wrong or expired code"})
	case err != nil:
		log.Printf("reset password: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
	default:
		w.WriteHeader(http.StatusNoContent)
	}
}

// handleSetMemberPassword is how kids, who have no email, get back in.
func (s *Server) handleSetMemberPassword(w http.ResponseWriter, r *http.Request) {
	p, _ := PrincipalFrom(r.Context())
	var req setPasswordRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	id := chi.URLParam(r, "id")
	if id == p.UserID {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "use Forgot password for your own account"})
		return
	}
	if !passwordOK(req.Password) {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "password must be 8 to 72 characters"})
		return
	}
	memberResult(w, s.store.SetMemberPassword(r.Context(), p.HouseholdID, id, req.Password))
}
