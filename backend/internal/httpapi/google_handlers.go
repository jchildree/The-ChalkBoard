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

// handleGoogleConnectURL returns the Google consent URL as JSON so the Android
// client can open it in a browser without following a redirect.
// Auth-required: the household ID from the principal becomes the OAuth state param.
func (s *Server) handleGoogleConnectURL(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	url := s.google.OAuth.AuthCodeURL(principal.HouseholdID,
		oauth2.AccessTypeOffline, oauth2.ApprovalForce)
	writeJSON(w, http.StatusOK, map[string]string{"url": url})
}

// handleGoogleCallback exchanges the auth code for a refresh token, encrypts it,
// and stores it under the household identified by the state param.
// NOT auth-required: this endpoint receives a browser redirect from Google.
func (s *Server) handleGoogleCallback(w http.ResponseWriter, r *http.Request) {
	householdID := r.URL.Query().Get("state")
	if householdID == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "missing state"})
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

	if err := s.google.Accounts.SaveAccount(r.Context(), householdID, "", enc, google.CalendarReadonlyScope); err != nil {
		log.Printf("google callback: save: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusOK, map[string]string{"status": "connected"})
}

// handleGoogleStatus reports whether this household has connected Google Calendar.
// Auth-required.
func (s *Server) handleGoogleStatus(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	connected, err := s.google.Accounts.HasAccount(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("google status: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]bool{"connected": connected})
}
