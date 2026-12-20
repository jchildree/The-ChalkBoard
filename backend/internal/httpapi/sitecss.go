package httpapi

import (
	_ "embed"
	"net/http"
)

//go:embed site.css
var siteCSS []byte

// handleSiteCSS serves the shared stylesheet used by the plain server pages.
func (s *Server) handleSiteCSS(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "text/css; charset=utf-8")
	w.Header().Set("Cache-Control", "public, max-age=300")
	_, _ = w.Write(siteCSS)
}
