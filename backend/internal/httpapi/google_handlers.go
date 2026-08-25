package httpapi

import (
	"log"
	"net/http"

	"golang.org/x/oauth2"

	"github.com/chalkboard/api/internal/google"
)

// GoogleDeps carries the OAuth config, account store, and token key the Google
// handlers and poll worker need. Nil when the integration is not configured.
type GoogleDeps struct {
	OAuth    *oauth2.Config
	Accounts *google.Store
	Key      []byte
}

// handleGoogleConnect redirects the authenticated user to Google's consent
// screen. state carries the household id so the callback can bind the returned
// refresh token to the right household.
func (s *Server) handleGoogleConnect(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	url := s.google.OAuth.AuthCodeURL(principal.HouseholdID,
		oauth2.AccessTypeOffline, oauth2.ApprovalForce)
	http.Redirect(w, r, url, http.StatusFound)
}

// handleGoogleCallback exchanges the auth code for a refresh token, encrypts it,
// and stores it under the authenticated household. Requested scope is
// calendar.readonly.
func (s *Server) handleGoogleCallback(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	if r.URL.Query().Get("state") != principal.HouseholdID {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid state"})
		return
	}

	code := r.URL.Query().Get("code")
	if code == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "missing code"})
		return
	}

	tok, err := s.google.OAuth.Exchange(r.Context(), code)
	if err != nil {
		log.Printf("google callback: exchange failed")
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "google exchange failed"})
		return
	}
	if tok.RefreshToken == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "no refresh token returned"})
		return
	}

	enc, err := google.EncryptToken(s.google.Key, tok.RefreshToken)
	if err != nil {
		log.Printf("google callback: encrypt: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	if err := s.google.Accounts.SaveAccount(r.Context(), principal.HouseholdID, principal.UserID, enc, google.CalendarReadonlyScope); err != nil {
		log.Printf("google callback: save: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusOK, map[string]string{"status": "connected"})
}
