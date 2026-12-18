package httpapi

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

func TestGuidePageServesRenderedGuide(t *testing.T) {
	rec := httptest.NewRecorder()
	(&Server{}).handleGuidePage(rec, httptest.NewRequest(http.MethodGet, "/guide", nil))
	body := rec.Body.String()
	if rec.Code != http.StatusOK {
		t.Fatalf("status %d", rec.Code)
	}
	for _, want := range []string{"<h1>The Chalkboard - User Guide</h1>", "<table>", "Quick start"} {
		if !strings.Contains(body, want) {
			t.Errorf("guide page is missing %q", want)
		}
	}
}
