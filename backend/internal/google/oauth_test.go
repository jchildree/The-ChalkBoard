package google

import (
	"bytes"
	"testing"
)

func TestEncryptDecryptRoundTrip(t *testing.T) {
	key := bytes.Repeat([]byte("k"), 32)
	plaintext := "1//refresh-token-abc123"

	sealed, err := EncryptToken(key, plaintext)
	if err != nil {
		t.Fatalf("encrypt: %v", err)
	}
	if bytes.Contains(sealed, []byte(plaintext)) {
		t.Fatal("ciphertext contains plaintext token")
	}

	got, err := DecryptToken(key, sealed)
	if err != nil {
		t.Fatalf("decrypt: %v", err)
	}
	if got != plaintext {
		t.Fatalf("round trip mismatch: got %q want %q", got, plaintext)
	}
}

func TestEncryptTokenNonceIsRandom(t *testing.T) {
	key := bytes.Repeat([]byte("k"), 32)
	a, err := EncryptToken(key, "same")
	if err != nil {
		t.Fatalf("encrypt a: %v", err)
	}
	b, err := EncryptToken(key, "same")
	if err != nil {
		t.Fatalf("encrypt b: %v", err)
	}
	if bytes.Equal(a, b) {
		t.Fatal("two encryptions of the same plaintext produced identical ciphertext")
	}
}

func TestEncryptTokenRejectsBadKeyLength(t *testing.T) {
	if _, err := EncryptToken([]byte("short"), "x"); err != ErrKeyLength {
		t.Fatalf("want ErrKeyLength, got %v", err)
	}
}

func TestDecryptTokenWrongKeyFails(t *testing.T) {
	sealed, err := EncryptToken(bytes.Repeat([]byte("a"), 32), "secret")
	if err != nil {
		t.Fatalf("encrypt: %v", err)
	}
	if _, err := DecryptToken(bytes.Repeat([]byte("b"), 32), sealed); err == nil {
		t.Fatal("decrypt with wrong key should fail")
	}
}
