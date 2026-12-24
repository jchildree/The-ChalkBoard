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

func TestSiteStyles(t *testing.T) {
	rec := httptest.NewRecorder()
	(&Server{}).handleSiteCSS(rec, httptest.NewRequest(http.MethodGet, "/site.css", nil))
	if rec.Code != http.StatusOK || !strings.HasPrefix(rec.Header().Get("Content-Type"), "text/css") || !strings.Contains(rec.Body.String(), "--plastic") {
		t.Fatalf("site.css: got %d %q", rec.Code, rec.Header().Get("Content-Type"))
	}

	rec = httptest.NewRecorder()
	writePage(rec, http.StatusOK, "T", "<p>x</p>")
	csp := rec.Header().Get("Content-Security-Policy")
	if !strings.Contains(rec.Body.String(), `href="/site.css"`) || !strings.Contains(csp, "style-src 'self'") || !strings.Contains(csp, "font-src data:") {
		t.Fatalf("page must link the stylesheet and allow it: csp=%q", csp)
	}
	// No inline styles or scripts: the policy does not allow them.
	for _, bad := range []string{"<style", " style=", "<script", "onclick="} {
		if strings.Contains(rec.Body.String(), bad) || strings.Contains(landingBody, bad) {
			t.Fatalf("page must not contain %q", bad)
		}
	}
}
