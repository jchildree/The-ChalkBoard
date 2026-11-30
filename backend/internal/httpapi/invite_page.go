package httpapi

import (
	"fmt"
	"net/http"
	"regexp"
)

// Invite codes are unpadded base32. Anything else is rejected, so the code is
// safe to write into the page.
var inviteCodePattern = regexp.MustCompile(`^[A-Z2-7]{1,64}$`)

// Mail and message apps only make http(s) addresses tappable, so the invite
// links here and this page hands off to the app.
const invitePage = `<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Join The Chalkboard</title></head>
<body>
<h1>Join our family on The Chalkboard</h1>
<p><a href="chalkboard://invite?code=%[1]s"><big><b>Open The Chalkboard</b></big></a></p>
<p>If nothing happens, install the app, tap "Have an invite? Enter code" and enter:</p>
<p><big><b>%[1]s</b></big></p>
</body>
</html>
`

func (s *Server) handleInvitePage(w http.ResponseWriter, r *http.Request) {
	code := r.URL.Query().Get("code")
	if !inviteCodePattern.MatchString(code) {
		http.Error(w, "This invite link is not valid.", http.StatusBadRequest)
		return
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	fmt.Fprintf(w, invitePage, code)
}
