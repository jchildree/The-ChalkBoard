package httpapi

import (
	"context"
	"errors"
	"fmt"
	"html"
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/auth"
)

type deleteAccountRequest struct {
	Password string `json:"password"`
}

// handleDeleteAccount is the in-app deletion. A wrong password is 403, not 401: the app
// treats 401 as a dead session and wipes the phone.
func (s *Server) handleDeleteAccount(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	var req deleteAccountRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	_, err := s.store.DeleteAccount(r.Context(), principal.HouseholdID, principal.UserID, req.Password)
	switch {
	case errors.Is(err, auth.ErrInvalidCredentials):
		writeJSON(w, http.StatusForbidden, map[string]string{"error": "wrong password"})
	case err != nil:
		log.Printf("delete account: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
	default:
		w.WriteHeader(http.StatusNoContent)
	}
}

// writePage sends a plain page. body is trusted HTML written in this package.
func writePage(w http.ResponseWriter, status int, title, body string) {
	writeShell(w, status, "no-store", renderPage("page", title, body))
}

// Own policy so the shared stylesheet, its embedded fonts and the artwork load;
// the proxy only adds its lock-down default when none is set.
const pageCSP = "default-src 'none'; style-src 'self'; img-src 'self'; font-src data:; form-action 'self'; base-uri 'none'; frame-ancestors 'none'"

// renderPage wraps trusted HTML in the shared shell. class is a layout from site.css.
func renderPage(class, title, body string) []byte {
	return []byte(fmt.Sprintf(pageShell, title, body, class))
}

func writeShell(w http.ResponseWriter, status int, cache string, page []byte) {
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Cache-Control", cache)
	w.Header().Set("Content-Security-Policy", pageCSP)
	w.WriteHeader(status)
	_, _ = w.Write(page)
}

const pageShell = `<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>%[1]s</title><meta name="theme-color" content="#06110e">
<link rel="icon" href="/favicon.svg" type="image/svg+xml"><link rel="stylesheet" href="/site.css"></head>
<body>
<a class="skip-link" href="#main">Skip to content</a>
<header class="site-header"><div class="site-header__inner">
<a class="brand" href="/"><span class="brand-mark">C</span>The Chalkboard</a>
<nav class="site-nav"><a href="/app/">Web app</a><a href="/guide">Guide</a><a href="/privacy">Privacy</a></nav>
</div></header>
<main id="main" class="%[3]s">
<h1>%[1]s</h1>
%[2]s
</main>
<footer class="site-footer"><div class="site-footer__inner">
<p>&copy; 2026 Greenside Gaming</p>
<div class="footer-links"><a href="/guide">User guide</a><a href="/privacy">Privacy</a><a href="/delete-account">Delete account</a></div>
</div></footer>
</body>
</html>
`

const deleteAccountTitle = "Delete your Chalkboard account"

const deleteAccountForm = `<p>This permanently deletes your account and cannot be undone.</p>
<ul>
<li>Your sign-in details and step history are deleted.</li>
<li>Shared family records stay with your family.</li>
<li><b>If you are the only admin, the whole family is deleted</b>: every member's account and all
shared recipes, lists, calendar, documents and health entries. To keep them, first make another
person an admin in the app under Family members.</li>
</ul>
<form method="post" action="/delete-account">
<p><label>Email or username<br><input name="email" autocomplete="username" required></label></p>
<p><label>Password<br><input name="password" type="password" autocomplete="current-password" required></label></p>
<p><label><input name="confirm" type="checkbox" value="yes" required> I understand this cannot be undone</label></p>
<p><button class="button" type="submit">Delete my account</button></p>
</form>
<p><a href="/privacy">Privacy policy</a></p>`

func (s *Server) handleDeleteAccountPage(w http.ResponseWriter, _ *http.Request) {
	writePage(w, http.StatusOK, deleteAccountTitle, deleteAccountForm)
}

// handleDeleteAccountForm is the deletion route for people who no longer have the app.
func (s *Server) handleDeleteAccountForm(w http.ResponseWriter, r *http.Request) {
	r.Body = http.MaxBytesReader(w, r.Body, 4096)
	email, idOK := auth.Identifier(r.PostFormValue("email"))
	password := r.PostFormValue("password")
	if !idOK || email == "" || password == "" || r.PostFormValue("confirm") != "yes" {
		writePage(w, http.StatusBadRequest, deleteAccountTitle, `<p><b>Fill in every field.</b></p>`+deleteAccountForm)
		return
	}
	err := s.deleteByPassword(r.Context(), email, password)
	if errors.Is(err, auth.ErrInvalidCredentials) {
		writePage(w, http.StatusForbidden, deleteAccountTitle, `<p><b>That sign-in did not match.</b></p>`+deleteAccountForm)
		return
	}
	if err != nil {
		log.Printf("delete account page: %v", err)
		writePage(w, http.StatusInternalServerError, deleteAccountTitle, `<p>Something went wrong. Nothing was deleted. Try again.</p>`)
		return
	}
	writePage(w, http.StatusOK, "Account deleted", `<p>Your account has been deleted. You can remove the app from your phone.</p>`)
}

func (s *Server) deleteByPassword(ctx context.Context, email, password string) error {
	sess, err := s.store.Login(ctx, email, password)
	if err != nil {
		return err
	}
	// The session just created is removed along with the account.
	_, err = s.store.DeleteAccount(ctx, sess.HouseholdID, sess.UserID, password)
	return err
}

// Update this text whenever the app starts collecting or sharing something new, including
// when a feature in the app's LaunchFlags is turned on.
const privacyBody = `<p>Last updated: 5 December 2026.</p>
<p>The Chalkboard is a family organizer. This page says what it collects, why, and how to delete it.
Families on the free plan see ads from Google (see Ads below). Plus families and children never do.
There are no analytics tools, and your information is not sold.</p>

<h2>What is stored on the server</h2>
<ul>
<li><b>Account:</b> name, email address or username, a scrambled (hashed) password, family name and role.
An email address entered on an invite is stored with the invite.</li>
<li><b>Family content:</b> calendar events, tasks, chores and who they are assigned to, kid requests, recipes, meal plans, allergens,
shopping and pantry lists, prices, projects and budgets, documents and their attached files.</li>
<li><b>Health and fitness:</b> weight, walk and workout entries you add. If you connect Health Connect,
your daily step count, active calories and active minutes.</li>
</ul>
<p>Your family's members can see the family content. Other families cannot, except for a recipe your family
<a href="#community">chooses to share</a> (see Community recipes below).</p>

<h2 id="community">Community recipes</h2>
<p>Chalkboard Plus families can browse recipes shared by other families, and share their own.</p>
<ul>
<li><b>Sharing is your choice.</b> A recipe is shared only when someone in your family taps Share with Community on it.
Nothing else in your family's content is shared.</li>
<li><b>What others see:</b> the recipe's title, description, ingredients, steps, cooking time, cuisine, allergens
and picture. Your name, your family's name and your account are not shown with it.</li>
<li><b>Who can see it:</b> families on Chalkboard Plus, including Founders.</li>
<li><b>Taking it back:</b> deleting the recipe removes it from the community list. Families that already
added a copy to their own cookbook keep that copy.</li>
<li><b>Reporting:</b> Plus families can flag a community recipe, and one that enough families flag is hidden.</li>
<li>Do not put personal details in a recipe you share.</li>
</ul>

<h2>Location</h2>
<p>When you start a GPS walk, the phone uses your location, including while the app is in the
background, to measure the distance. It shows a notification while it does. The route and your
coordinates are not saved or sent to the server; the date and distance are.</p>

<h2>Health Connect</h2>
<p>Health Connect access is optional and read-only. The data is used only to show your activity in the
app. It is not used for advertising and not shared with anyone outside the services listed below.
You can withdraw access in the Health Connect settings at any time.</p>

<h2>Ads</h2>
<p>On the free plan, the app shows ads from Google AdMob: one when the app opens, an occasional ad after
you add something, and a small card while cooking. Ads are never shown to Chalkboard Plus families or to
children's accounts.</p>
<ul>
<li><b>What Google receives:</b> your phone's advertising ID, network address, device type and how you
interact with the ads. Your family content, such as recipes, lists and calendar, is not shared with
advertisers.</li>
<li><b>Consent:</b> where the law requires it, including the EU, UK and some US states, the app asks for
your choice before any ad loads. You can change it at any time under Settings, Ad privacy choices.</li>
<li><b>Your advertising ID:</b> you can reset or delete it in your phone's Android settings, under
Privacy, Ads.</li>
<li>Google's use of this information is described in
<a href="https://policies.google.com/technologies/partner-sites">How Google uses information from sites or apps that use our services</a>.</li>
</ul>

<h2>When information goes elsewhere</h2>
<ul>
<li><b>Ask Gemini:</b> only when you choose it, your question and a summary of household information
are handed to Google Gemini under your own Google account. Google's privacy policy then applies.</li>
<li><b>Recipe links and pictures:</b> importing a link makes the server visit that website. Showing a
recipe picture may load it from the website that hosts it, which sees your phone's network address.</li>
<li><b>Google services on your phone:</b> location and Health Connect are provided by Android and Google.</li>
<li><b>Password reset:</b> if you ask for a reset code, it is emailed to you through our email provider.</li>
<li><b>Hosting:</b> network and storage providers that run the server or keep backup copies handle the
data on our behalf.</li>
</ul>

<h2>On your phone</h2>
<p>The app keeps a copy of your family's information so it works offline. Signing out removes it.</p>

<h2>Security</h2>
<p>The released app connects to the server over an encrypted (HTTPS) connection. No system is perfectly
secure.</p>

<h2>Children</h2>
<p>A child can only use the app through an account invited by a family admin. Children sign in with a
username and need no email address. A family admin can set a new password for a member's account, or remove it, under Family members.</p>

<h2>Keeping and deleting</h2>
<p>Information is kept until you delete it or delete your account. You can delete your account in the
app under Settings, or on the <a href="/delete-account">account deletion page</a>.</p>
<ul>
<li>Deleting your account removes your sign-in details and step history.</li>
<li>Shared family records, including walk, weight and workout entries, stay with the family because they
belong to the family rather than to one person.</li>
<li>When the only admin deletes their account, the whole family and all its information are deleted.</li>
<li>Deleted information can remain in backups for up to 30 days.</li>
</ul>

<h2>Changes and contact</h2>
<p>Changes to this policy appear on this page with a new date.</p>
<p>%s</p>`

func (s *Server) handlePrivacyPage(w http.ResponseWriter, _ *http.Request) {
	contact := "Questions or requests: contact the person who runs this Chalkboard server."
	if s.privacyEmail != "" {
		contact = "Questions or requests: " + html.EscapeString(s.privacyEmail)
	}
	writePage(w, http.StatusOK, "The Chalkboard privacy policy", fmt.Sprintf(privacyBody, contact))
}
