package httpapi

import (
	"net/http"
	"strings"
)

const playURL = "https://play.google.com/store/apps/details?id=org.greensidegaming.chalkboard"

const landingBody = `<p>The family organizer: calendar, tasks, recipes, shopping and more.</p>
<p><a href="` + playURL + `"><b>Get it on Google Play</b></a></p>
<p>iPhone: <a href="/app/"><b>Open the web app</b></a>, then tap Share and Add to Home Screen.</p>
<p><a href="/guide">User guide</a> | <a href="/privacy">Privacy</a></p>`

// handleLandingPage sends Android phones straight to Play; everyone else sees the page.
func (s *Server) handleLandingPage(w http.ResponseWriter, r *http.Request) {
	if strings.Contains(r.UserAgent(), "Android") {
		http.Redirect(w, r, playURL, http.StatusFound)
		return
	}
	writePage(w, http.StatusOK, "The Chalkboard", landingBody)
}
