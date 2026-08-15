package httpapi

import "net/http"

var roleRank = map[string]int{"kid": 1, "adult": 2, "admin": 3}

// RequireRole rejects a request whose principal ranks below min. It must run
// inside a group that already applied requireAuth.
func (s *Server) requireRole(min string) func(http.Handler) http.Handler {
	want := roleRank[min]
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			p, ok := PrincipalFrom(r.Context())
			if !ok || roleRank[p.Role] < want {
				writeJSON(w, http.StatusForbidden, map[string]string{"error": "forbidden"})
				return
			}
			next.ServeHTTP(w, r.WithContext(r.Context()))
		})
	}
}
