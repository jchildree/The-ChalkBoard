package httpapi

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

func TestLandingPage(t *testing.T) {
	req := httptest.NewRequest(http.MethodGet, "/", nil)
	req.Header.Set("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
	rec := httptest.NewRecorder()
	(&Server{}).handleLandingPage(rec, req)
	if rec.Code != http.StatusFound || rec.Header().Get("Location") != playURL {
		t.Fatalf("android: got %d %q", rec.Code, rec.Header().Get("Location"))
	}

	rec = httptest.NewRecorder()
	(&Server{}).handleLandingPage(rec, httptest.NewRequest(http.MethodGet, "/", nil))
	if rec.Code != http.StatusOK || !strings.Contains(rec.Body.String(), playURL) || !strings.Contains(rec.Body.String(), `href="/app/"`) {
		t.Fatalf("desktop: got %d", rec.Code)
	}
}
