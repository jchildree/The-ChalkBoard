package httpapi

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/jackc/pgx/v5/pgxpool"
)

func TestIntegrationContactSendsWithTheSendersAddress(t *testing.T) {
	var replyTo, body string
	h := integrationServer(t)
	token := signupToken(t, h, "Contact House")

	post := func(handler http.Handler, payload string) int {
		req := httptest.NewRequest(http.MethodPost, "/v1/contact", strings.NewReader(payload))
		req.Header.Set("Authorization", "Bearer "+token)
		rec := httptest.NewRecorder()
		handler.ServeHTTP(rec, req)
		return rec.Code
	}

	if got := post(h, `{"message":"hello"}`); got != http.StatusServiceUnavailable {
		t.Fatalf("unconfigured status = %d, want 503", got)
	}
	sending := integrationServerWith(t, func(s *Server, _ *pgxpool.Pool) *Server {
		return s.WithContact(func(r, _, b string) error {
			replyTo, body = r, b
			return nil
		})
	})
	if got := post(sending, `{"message":"  "}`); got != http.StatusBadRequest {
		t.Fatalf("blank status = %d, want 400", got)
	}
	if got := post(sending, `{"message":"The timer is great"}`); got != http.StatusNoContent {
		t.Fatalf("send status = %d, want 204", got)
	}
	if !strings.Contains(replyTo, "@") || !strings.Contains(body, "The timer is great") {
		t.Fatalf("replyTo = %q body = %q", replyTo, body)
	}
}
