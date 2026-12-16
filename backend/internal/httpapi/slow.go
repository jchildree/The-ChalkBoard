package httpapi

import (
	"context"
	"net/http"
	"time"
)

// Routes that wait on Claude, a remote site or a mail server outlast the server-wide write
// timeout. The app waits longer than slowWriteTimeout (see ApiClient.kt).
const (
	slowWorkTimeout  = 90 * time.Second
	slowWriteTimeout = 100 * time.Second
)

// slowRoute gives one request more time. The work is cancelled before the connection's
// deadline, so the client still gets an error response.
func slowRoute(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		// Not supported by test recorders; the default timeout then applies.
		_ = http.NewResponseController(w).SetWriteDeadline(time.Now().Add(slowWriteTimeout))
		ctx, cancel := context.WithTimeout(r.Context(), slowWorkTimeout)
		defer cancel()
		next.ServeHTTP(w, r.WithContext(ctx))
	})
}
