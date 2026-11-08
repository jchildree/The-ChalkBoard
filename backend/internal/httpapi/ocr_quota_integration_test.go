package httpapi

import (
	"encoding/base64"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/inbox"
)

func ocrQuotaServer(t *testing.T, daily, weekly int) http.Handler {
	t.Helper()
	return integrationServerWith(t, func(s *Server, pool *pgxpool.Pool) *Server {
		return s.WithInboxOCR(fakeExtractor{}).WithOCRQuota(inbox.NewQuota(pool, daily, weekly))
	})
}

func scan(t *testing.T, h http.Handler, token string) (int, string, string) {
	t.Helper()
	img := base64.StdEncoding.EncodeToString([]byte("img"))
	req := httptest.NewRequest(http.MethodPost, "/v1/inbox/ocr", strings.NewReader(`{"image_base64":"`+img+`"}`))
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	return rec.Code, rec.Header().Get("Retry-After"), rec.Body.String()
}

func TestIntegrationOCRDailyLimit(t *testing.T) {
	h := ocrQuotaServer(t, 2, 10)
	token := signupToken(t, h, "OCR Daily House")

	for i := 0; i < 2; i++ {
		if code, _, body := scan(t, h, token); code != http.StatusOK {
			t.Fatalf("scan %d = %d %s, want 200", i+1, code, body)
		}
	}
	code, retry, body := scan(t, h, token)
	if code != http.StatusTooManyRequests || !strings.Contains(body, `"scope":"daily"`) || retry == "" {
		t.Fatalf("third scan = %d retry=%q %s, want 429 daily with Retry-After", code, retry, body)
	}

	other := signupToken(t, h, "OCR Other House")
	if code, _, _ := scan(t, h, other); code != http.StatusOK {
		t.Fatalf("other household blocked by another household's limit: %d", code)
	}
}

func TestIntegrationOCRWeeklyLimit(t *testing.T) {
	h := ocrQuotaServer(t, 10, 2)
	token := signupToken(t, h, "OCR Weekly House")

	for i := 0; i < 2; i++ {
		scan(t, h, token)
	}
	code, _, body := scan(t, h, token)
	if code != http.StatusTooManyRequests || !strings.Contains(body, `"scope":"weekly"`) {
		t.Fatalf("third scan = %d %s, want 429 weekly", code, body)
	}
}
