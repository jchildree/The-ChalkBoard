package auth

import (
	"log"

	"golang.org/x/crypto/bcrypt"
)

// dummyHash is a precomputed bcrypt hash used to equalize the timing of login
// failure paths. Comparing against it costs the same as comparing against a
// real user's hash, so an attacker cannot distinguish "no such account" or
// "account without a password set" from a wrong password by response latency.
// It uses bcrypt.DefaultCost to match HashPassword.
var dummyHash []byte

func init() {
	h, err := bcrypt.GenerateFromPassword([]byte("dummy-password-for-timing-equalization"), bcrypt.DefaultCost)
	if err != nil {
		log.Fatalf("auth: bcrypt init: %v", err)
	}
	dummyHash = h
}

// CheckDummyPassword pays a bcrypt comparison cost against the dummy hash so
// login failure paths take the same time as a real check. Result is discarded.
func CheckDummyPassword(plain string) {
	_ = bcrypt.CompareHashAndPassword(dummyHash, []byte(plain))
}

func HashPassword(plain string) (string, error) {
	h, err := bcrypt.GenerateFromPassword([]byte(plain), bcrypt.DefaultCost)
	if err != nil {
		return "", err
	}
	return string(h), nil
}

func CheckPassword(hash, plain string) bool {
	return bcrypt.CompareHashAndPassword([]byte(hash), []byte(plain)) == nil
}
