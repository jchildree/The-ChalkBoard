package httpapi

import (
	_ "embed"
	"net/http"
)

//go:embed site.css
var siteCSS []byte

//go:embed mech-kit-lime.svg
var mechSVG []byte

//go:embed favicon.svg
var faviconSVG []byte

// serveSVG serves artwork copied from the greensidegaming.org home pages.
func serveSVG(svg []byte) http.HandlerFunc {
	return func(w http.ResponseWriter, _ *http.Request) {
		w.Header().Set("Content-Type", "image/svg+xml")
		w.Header().Set("Cache-Control", "public, max-age=300")
		_, _ = w.Write(svg)
	}
}

// handleSiteCSS serves the shared stylesheet used by the plain server pages.
func (s *Server) handleSiteCSS(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "text/css; charset=utf-8")
	w.Header().Set("Cache-Control", "public, max-age=300")
	_, _ = w.Write(siteCSS)
}
