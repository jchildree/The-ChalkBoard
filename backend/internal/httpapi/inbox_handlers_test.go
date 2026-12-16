package httpapi

import (
	"context"
	"encoding/base64"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/chalkboard/api/internal/auth"
	"github.com/chalkboard/api/internal/inbox"
)

type fakeExtractor struct {
	items []inbox.LineItem
	err   error
}

func (f fakeExtractor) Extract(_ context.Context, _ string, _ []byte) ([]inbox.LineItem, error) {
	return f.items, f.err
}

func ocrRequestWithPrincipal(body string) *http.Request {
	r := httptest.NewRequest(http.MethodPost, "/v1/inbox/ocr", strings.NewReader(body))
	ctx := context.WithValue(r.Context(), principalKey, auth.Principal{HouseholdID: "h", UserID: "u"})
	return r.WithContext(ctx)
}

func TestInboxOCRReturnsItems(t *testing.T) {
	s := &Server{ocr: fakeExtractor{items: []inbox.LineItem{{Name: "Milk", Quantity: 2, Unit: "gal", PriceCents: 399}}}}

	img := base64.StdEncoding.EncodeToString([]byte("fake-image-bytes"))
	w := httptest.NewRecorder()
	s.handleInboxOCR(w, ocrRequestWithPrincipal(`{"image_base64":"`+img+`","media_type":"image/png"}`))

	if w.Code != http.StatusOK {
		t.Fatalf("status: got %d want 200 (%s)", w.Code, w.Body.String())
	}
	var resp ocrResponse
	if err := json.Unmarshal(w.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode: %v", err)
	}
	if len(resp.Items) != 1 || resp.Items[0].Name != "Milk" || resp.Items[0].PriceCents != 399 {
		t.Fatalf("unexpected items: %+v", resp.Items)
	}
}

func TestInboxOCRMissingImage(t *testing.T) {
	s := &Server{ocr: fakeExtractor{}}
	w := httptest.NewRecorder()
	s.handleInboxOCR(w, ocrRequestWithPrincipal(`{"media_type":"image/png"}`))
	if w.Code != http.StatusBadRequest {
		t.Fatalf("status: got %d want 400", w.Code)
	}
}

func TestInboxOCRExtractorError(t *testing.T) {
	s := &Server{ocr: fakeExtractor{err: errors.New("boom")}}
	img := base64.StdEncoding.EncodeToString([]byte("x"))
	w := httptest.NewRecorder()
	s.handleInboxOCR(w, ocrRequestWithPrincipal(`{"image_base64":"`+img+`"}`))
	if w.Code != http.StatusInternalServerError {
		t.Fatalf("status: got %d want 500", w.Code)
	}
}

type fakeLimiter struct{ err error }

func (f fakeLimiter) Take(context.Context, string) error { return f.err }

func TestInboxOCRQuotaExceededReturns429(t *testing.T) {
	s := &Server{
		ocr:      fakeExtractor{},
		ocrQuota: fakeLimiter{err: &inbox.QuotaError{Scope: "daily", RetryAfter: 90 * time.Second}},
	}
	img := base64.StdEncoding.EncodeToString([]byte("x"))
	w := httptest.NewRecorder()
	s.handleInboxOCR(w, ocrRequestWithPrincipal(`{"image_base64":"`+img+`"}`))

	if w.Code != http.StatusTooManyRequests {
		t.Fatalf("status: got %d want 429 (%s)", w.Code, w.Body.String())
	}
	if w.Header().Get("Retry-After") != "90" || !strings.Contains(w.Body.String(), `"scope":"daily"`) {
		t.Fatalf("headers/body wrong: %v %s", w.Header(), w.Body.String())
	}
}

// A phone photo is well over the 1 MiB limit on ordinary JSON routes.
func TestInboxOCRAcceptsPhotoSizedImage(t *testing.T) {
	s := &Server{ocr: fakeExtractor{}}
	img := base64.StdEncoding.EncodeToString(make([]byte, 4<<20))
	w := httptest.NewRecorder()
	s.handleInboxOCR(w, ocrRequestWithPrincipal(`{"image_base64":"`+img+`"}`))

	if w.Code != http.StatusOK {
		t.Fatalf("status: got %d want 200 (%s)", w.Code, w.Body.String())
	}
}
