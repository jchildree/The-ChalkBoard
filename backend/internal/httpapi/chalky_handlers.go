package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/chalky"
)

type chalkyMessage struct {
	Role string `json:"role"`
	Text string `json:"text"`
}

type chalkyChatRequest struct {
	Context  string          `json:"context"`
	Messages []chalkyMessage `json:"messages"`
}

type chalkyChatResponse struct {
	Reply string `json:"reply"`
}

// handleChalkyChat is stateless: the client sends the full history each turn and
// nothing is persisted server-side.
func (s *Server) handleChalkyChat(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	if !s.requirePlus(w, r, principal) {
		return
	}

	var req chalkyChatRequest
	if !decodeJSON(w, r, &req) {
		return
	}

	if len(req.Messages) == 0 {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "messages are required"})
		return
	}
	if len(req.Messages) > maxMessages {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many messages"})
		return
	}

	history := make([]chalky.Message, len(req.Messages))
	for i, m := range req.Messages {
		history[i] = chalky.Message{Role: m.Role, Text: m.Text}
	}

	reply, err := s.chalky.Reply(r.Context(), req.Context, history)
	if err != nil {
		log.Printf("chalky chat: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusOK, chalkyChatResponse{Reply: reply})
}
