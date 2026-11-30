package httpapi

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

func TestInvitePage(t *testing.T) {
	h := NewServer(nil, nil, nil).Router()
	get := func(query string) *httptest.ResponseRecorder {
		w := httptest.NewRecorder()
		h.ServeHTTP(w, httptest.NewRequest(http.MethodGet, "/invite"+query, nil))
		return w
	}

	ok := get("?code=ABCD2345EFGH6723")
	if ok.Code != http.StatusOK || !strings.Contains(ok.Body.String(), `href="chalkboard://invite?code=ABCD2345EFGH6723"`) {
		t.Fatalf("valid code: status %d body %q", ok.Code, ok.Body.String())
	}
	for _, bad := range []string{"", "?code=%22%3E%3Cscript%3E", "?code=abc"} {
		if w := get(bad); w.Code != http.StatusBadRequest || strings.Contains(w.Body.String(), "<script>") {
			t.Fatalf("%q: status %d body %q", bad, w.Code, w.Body.String())
		}
	}
}
