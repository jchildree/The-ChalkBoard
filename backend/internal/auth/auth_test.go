package auth

import "testing"

func TestPasswordRoundtrip(t *testing.T) {
	hash, err := HashPassword("correct horse battery staple")
	if err != nil {
		t.Fatalf("hash: %v", err)
	}
	if !CheckPassword(hash, "correct horse battery staple") {
		t.Fatal("correct password rejected")
	}
	if CheckPassword(hash, "wrong password") {
		t.Fatal("wrong password accepted")
	}
}

func TestSessionTokenDistinctAndHashes(t *testing.T) {
	p1, h1, err := NewSessionToken()
	if err != nil {
		t.Fatalf("token 1: %v", err)
	}
	p2, h2, err := NewSessionToken()
	if err != nil {
		t.Fatalf("token 2: %v", err)
	}
	if p1 == p2 {
		t.Fatal("two tokens produced identical plaintext")
	}
	if HashToken(p1) != h1 {
		t.Fatal("HashToken does not match hash returned by NewSessionToken")
	}
	if HashToken(p2) != h2 {
		t.Fatal("HashToken does not match hash returned by NewSessionToken")
	}
}
