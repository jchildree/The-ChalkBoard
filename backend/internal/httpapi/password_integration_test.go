package httpapi

import (
	"fmt"
	"net/http"
	"regexp"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
)

func TestIntegrationPasswordReset(t *testing.T) {
	mails := make(chan string, 8)
	h := integrationServerWith(t, func(s *Server, _ *pgxpool.Pool) *Server {
		return s.WithPasswordReset(func(_, _, body string) error {
			mails <- body
			return nil
		})
	})
	const oldPass, newPass = "correcthorse1", "batterystaple2"
	email := uniqueEmail("reset")

	code, body, raw := do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "Reset House", "email": email, "display_name": "Parent", "password": oldPass,
	})
	if code != http.StatusCreated {
		t.Fatalf("signup = %d %s", code, raw)
	}
	parent, parentID := body["token"], body["user_id"]
	login := func(who, pass string) int {
		code, _, _ := do(t, h, http.MethodPost, "/v1/auth/login", "", map[string]string{"email": who, "password": pass})
		return code
	}
	reset := func(resetCode string) int {
		code, _, _ := do(t, h, http.MethodPost, "/v1/auth/reset", "", map[string]string{"email": email, "code": resetCode, "password": newPass})
		return code
	}

	// Parent sets a kid's password; the kid's old session ends.
	_, body, _ = do(t, h, http.MethodPost, "/v1/invites", parent, map[string]string{"role": "kid"})
	kidName := fmt.Sprintf("kid%d", time.Now().UnixNano())
	_, body, _ = do(t, h, http.MethodPost, "/v1/invites/accept", "", map[string]string{
		"code": body["code"], "email": kidName, "display_name": "Kid", "password": oldPass,
	})
	kid, kidID := body["token"], body["user_id"]
	code, _, _ = do(t, h, http.MethodPut, "/v1/household/members/"+parentID+"/password", kid, map[string]string{"password": newPass})
	if code != http.StatusForbidden {
		t.Fatalf("kid setting a password = %d, want 403", code)
	}
	code, _, raw = do(t, h, http.MethodPut, "/v1/household/members/"+kidID+"/password", parent, map[string]string{"password": newPass})
	if code != http.StatusNoContent {
		t.Fatalf("set kid password = %d %s", code, raw)
	}
	if code, _, _ = do(t, h, http.MethodGet, "/v1/me", kid, nil); code != http.StatusUnauthorized {
		t.Fatalf("kid still signed in: %d", code)
	}
	if got := login(kidName, newPass); got != http.StatusOK {
		t.Fatalf("kid login with new password = %d", got)
	}

	// Emailed code.
	code, _, raw = do(t, h, http.MethodPost, "/v1/auth/forgot", "", map[string]string{"email": email})
	if code != http.StatusAccepted {
		t.Fatalf("forgot = %d %s", code, raw)
	}
	var sent string
	select {
	case m := <-mails:
		sent = regexp.MustCompile(`\d{6}`).FindString(m)
	case <-time.After(5 * time.Second):
		t.Fatal("no reset email")
	}
	wrong := "000000"
	if sent == wrong {
		wrong = "000001"
	}
	if got := reset(wrong); got != http.StatusBadRequest {
		t.Fatalf("wrong code = %d", got)
	}
	if got := reset(sent); got != http.StatusNoContent {
		t.Fatalf("right code = %d", got)
	}
	if got := reset(sent); got != http.StatusBadRequest {
		t.Fatalf("code reused = %d", got)
	}
	if code, _, _ = do(t, h, http.MethodGet, "/v1/me", parent, nil); code != http.StatusUnauthorized {
		t.Fatalf("old session survived reset: %d", code)
	}
	if login(email, oldPass) != http.StatusUnauthorized || login(email, newPass) != http.StatusOK {
		t.Fatal("password was not replaced")
	}
}

func TestIntegrationPasswordResetGuessLimit(t *testing.T) {
	mails := make(chan string, 2)
	h := integrationServerWith(t, func(s *Server, _ *pgxpool.Pool) *Server {
		return s.WithPasswordReset(func(_, _, body string) error {
			mails <- body
			return nil
		})
	})
	email := uniqueEmail("guess")
	do(t, h, http.MethodPost, "/v1/households", "", map[string]string{
		"household_name": "Guess House", "email": email, "display_name": "Parent", "password": "correcthorse1",
	})
	do(t, h, http.MethodPost, "/v1/auth/forgot", "", map[string]string{"email": email})
	var sent string
	select {
	case m := <-mails:
		sent = regexp.MustCompile(`\d{6}`).FindString(m)
	case <-time.After(5 * time.Second):
		t.Fatal("no reset email")
	}
	wrong := "000000"
	if sent == wrong {
		wrong = "000001"
	}
	var last int
	for _, c := range []string{wrong, wrong, wrong, wrong, wrong, sent} {
		last, _, _ = do(t, h, http.MethodPost, "/v1/auth/reset", "", map[string]string{"email": email, "code": c, "password": "batterystaple2"})
	}
	if last != http.StatusBadRequest {
		t.Fatalf("right code after 5 wrong guesses = %d, want 400", last)
	}
}
