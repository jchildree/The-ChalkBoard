package httpapi

import (
	"fmt"
	"log"
	"net/http"
	"strings"
	"unicode/utf8"
)

const maxContactRunes = 4000

// ContactSender delivers a message to the app owner. The owner's address stays
// on the server; clients never see it.
type ContactSender func(replyTo, subject, body string) error

// WithContact enables sending from the contact form. When left unset
// /v1/contact answers 503.
func (s *Server) WithContact(send ContactSender) *Server {
	s.contact = send
	return s
}

func (s *Server) handleContact(w http.ResponseWriter, r *http.Request) {
	p, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	var req struct {
		Message string `json:"message"`
	}
	if !decodeJSON(w, r, &req) {
		return
	}
	message := strings.TrimSpace(req.Message)
	if message == "" || utf8.RuneCountInString(message) > maxContactRunes {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "message must be 1 to 4000 characters"})
		return
	}
	if s.contact == nil {
		writeJSON(w, http.StatusServiceUnavailable, map[string]string{"error": "contact is not set up"})
		return
	}

	name, email, err := s.store.NameAndEmail(r.Context(), p.HouseholdID, p.UserID)
	if err != nil {
		log.Printf("contact lookup: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	body := fmt.Sprintf("From: %s <%s>\nUser: %s\nHousehold: %s\n\n%s\n", name, email, p.UserID, p.HouseholdID, message)
	if err := s.contact(email, "Chalkboard message from "+name, body); err != nil {
		log.Printf("contact send: %v", err)
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "could not send"})
		return
	}
	w.WriteHeader(http.StatusNoContent)
}
