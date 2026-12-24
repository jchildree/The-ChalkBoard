package httpapi

import (
	"net/http"
	"strings"
)

const playURL = "https://play.google.com/store/apps/details?id=org.greensidegaming.chalkboard"

const landingBody = `<p class="lede">The family organizer: calendar, tasks, recipes, shopping and more.</p>
<div class="button-row">
<a class="button" href="` + playURL + `">Get it on Google Play</a>
<a class="button button--ghost" href="/app/">Open the web app (iPhone)</a>
</div>
<p class="muted">On iPhone, open the web app, then tap Share and Add to Home Screen.</p>`

// handleLandingPage sends Android phones straight to Play; everyone else sees the page.
func (s *Server) handleLandingPage(w http.ResponseWriter, r *http.Request) {
	if strings.Contains(r.UserAgent(), "Android") {
		http.Redirect(w, r, playURL, http.StatusFound)
		return
	}
	writeShell(w, http.StatusOK, "no-store", renderPage("hero", "The Chalkboard", landingBody))
}
