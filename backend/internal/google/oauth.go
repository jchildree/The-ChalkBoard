package google

import (
	"crypto/aes"
	"crypto/cipher"
	"crypto/rand"
	"errors"
	"fmt"
	"io"

	"golang.org/x/oauth2"
	googleoauth "golang.org/x/oauth2/google"
)

const CalendarReadonlyScope = "https://www.googleapis.com/auth/calendar.readonly"

var ErrKeyLength = errors.New("google token key must be 32 bytes")

// OAuthConfig builds the oauth2 config for the read-only calendar scope. The
// consent screen requests offline access + forced consent so Google always
// returns a refresh token on first connect.
func OAuthConfig(clientID, clientSecret, redirectURL string) *oauth2.Config {
	return &oauth2.Config{
		ClientID:     clientID,
		ClientSecret: clientSecret,
		RedirectURL:  redirectURL,
		Scopes:       []string{CalendarReadonlyScope},
		Endpoint:     googleoauth.Endpoint,
	}
}

// EncryptToken seals plaintext with AES-256-GCM under key. key must be 32 bytes.
// The 12-byte nonce is prepended to the ciphertext.
func EncryptToken(key []byte, plaintext string) ([]byte, error) {
	gcm, err := newGCM(key)
	if err != nil {
		return nil, err
	}
	nonce := make([]byte, gcm.NonceSize())
	if _, err := io.ReadFull(rand.Reader, nonce); err != nil {
		return nil, err
	}
	return gcm.Seal(nonce, nonce, []byte(plaintext), nil), nil
}

// DecryptToken reverses EncryptToken.
func DecryptToken(key, sealed []byte) (string, error) {
	gcm, err := newGCM(key)
	if err != nil {
		return "", err
	}
	if len(sealed) < gcm.NonceSize() {
		return "", fmt.Errorf("sealed token too short")
	}
	nonce, ct := sealed[:gcm.NonceSize()], sealed[gcm.NonceSize():]
	pt, err := gcm.Open(nil, nonce, ct, nil)
	if err != nil {
		return "", err
	}
	return string(pt), nil
}

func newGCM(key []byte) (cipher.AEAD, error) {
	if len(key) != 32 {
		return nil, ErrKeyLength
	}
	block, err := aes.NewCipher(key)
	if err != nil {
		return nil, err
	}
	return cipher.NewGCM(block)
}
