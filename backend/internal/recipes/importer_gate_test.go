package recipes

import (
	"context"
	"errors"
	"net/http"
	"net/http/httptest"
	"testing"
)

func TestImportWithoutStructuredDataAndNoClient(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		_, _ = w.Write([]byte("<html><body>just prose</body></html>"))
	}))
	defer srv.Close()

	_, err := ImportFromURL(context.Background(), srv.URL, nil)
	if !errors.Is(err, ErrNoStructuredData) {
		t.Fatalf("err = %v, want ErrNoStructuredData", err)
	}
}
