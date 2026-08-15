package httpapi

import (
	"context"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/auth"
)

func TestRequireRoleAllowsAndBlocks(t *testing.T) {
	s := &Server{}
	handler := s.requireRole("adult")(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		w.WriteHeader(http.StatusOK)
	}))

	cases := []struct {
		role string
		want int
	}{
		{"admin", http.StatusOK},
		{"adult", http.StatusOK},
		{"kid", http.StatusForbidden},
		{"", http.StatusForbidden},
	}
	for _, c := range cases {
		r := httptest.NewRequest(http.MethodPost, "/v1/invites", nil)
		ctx := context.WithValue(r.Context(), principalKey, auth.Principal{Role: c.role})
		w := httptest.NewRecorder()
		handler.ServeHTTP(w, r.WithContext(ctx))
		if w.Code != c.want {
			t.Errorf("role %q: got %d want %d", c.role, w.Code, c.want)
		}
	}
}
