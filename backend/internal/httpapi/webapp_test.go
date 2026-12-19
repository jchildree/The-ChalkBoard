package httpapi

import (
	"io/fs"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

func getWeb(p string) *httptest.ResponseRecorder {
	rec := httptest.NewRecorder()
	(&Server{}).handleWebApp(rec, httptest.NewRequest(http.MethodGet, p, nil))
	return rec
}

func TestWebAppServesShellAndAssets(t *testing.T) {
	cases := []struct{ path, ctype string }{
		{"/app/", "text/html"},
		{"/app/manifest.webmanifest", "application/manifest+json"},
		{"/app/sw.js", "javascript"},
		{"/app/js/home.js", "javascript"},
		{"/app/icon-192.png", "image/png"},
	}
	for _, c := range cases {
		rec := getWeb(c.path)
		if rec.Code != http.StatusOK || !strings.Contains(rec.Header().Get("Content-Type"), c.ctype) {
			t.Errorf("%s: got %d %q", c.path, rec.Code, rec.Header().Get("Content-Type"))
		}
	}
	if !strings.Contains(getWeb("/app/").Body.String(), `id="app"`) {
		t.Error("shell is missing the #app mount point")
	}
}

func TestWebAppRejectsUnknownAndDirectories(t *testing.T) {
	for _, p := range []string{"/app/nope", "/app/js/", "/app/../server.go"} {
		if rec := getWeb(p); rec.Code != http.StatusNotFound {
			t.Errorf("%s: got %d, want 404", p, rec.Code)
		}
	}
}

// The Caddy policy for /app/ has no 'unsafe-inline', so inline code would
// silently break on the Pi. Fail here instead.
func TestWebAppHasNoInlineScriptOrStyle(t *testing.T) {
	_ = fs.WalkDir(webFS, "web", func(p string, d fs.DirEntry, err error) error {
		if err != nil || d.IsDir() || !strings.HasSuffix(p, ".html") {
			return err
		}
		b, _ := webFS.ReadFile(p)
		s := string(b)
		for _, bad := range []string{"<style", " style=", " onclick=", "javascript:"} {
			if strings.Contains(s, bad) {
				t.Errorf("%s contains inline %q", p, bad)
			}
		}
		for _, part := range strings.Split(s, "<script")[1:] {
			if !strings.HasPrefix(strings.TrimSpace(strings.SplitN(part, ">", 2)[0]), "type=") && !strings.Contains(strings.SplitN(part, ">", 2)[0], "src=") {
				t.Errorf("%s has an inline <script>", p)
			}
		}
		return nil
	})
}
