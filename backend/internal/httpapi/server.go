package httpapi

import (
	"context"
	"encoding/json"
	"net"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/go-chi/chi/v5"
	"github.com/go-chi/chi/v5/middleware"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/auth"
	"github.com/chalkboard/api/internal/chalky"
	"github.com/chalkboard/api/internal/documents"
	"github.com/chalkboard/api/internal/entitlement"
	"github.com/chalkboard/api/internal/health"
	"github.com/chalkboard/api/internal/healthlogs"
	"github.com/chalkboard/api/internal/inbox"
	"github.com/chalkboard/api/internal/mealplan"
	"github.com/chalkboard/api/internal/pantry"
	"github.com/chalkboard/api/internal/prefs"
	"github.com/chalkboard/api/internal/pricing"
	"github.com/chalkboard/api/internal/projects"
	"github.com/chalkboard/api/internal/recipes"
	"github.com/chalkboard/api/internal/requests"
	"github.com/chalkboard/api/internal/shoplist"
	"github.com/chalkboard/api/internal/shopping"
	"github.com/chalkboard/api/internal/syncengine"
	"github.com/chalkboard/api/internal/tasks"
	"github.com/chalkboard/api/internal/workouts"
)

type ctxKey int

const principalKey ctxKey = iota

type Server struct {
	pool        *pgxpool.Pool
	store       *auth.Store
	sync        *syncengine.Store
	projects    *projects.Store
	recipes     *recipes.Store
	shopping    *shopping.Store
	requests    *requests.Store
	documents   *documents.Store
	tasks       *tasks.Store
	workouts    *workouts.Store
	pantry      *pantry.Store
	mealPlan    *mealplan.Store
	shopList    *shoplist.Store
	prefs       *prefs.Store
	health      *health.Store
	healthLogs  *healthlogs.Store
	entitlement *entitlement.Store
	playVerify  entitlement.Verifier
	pricing     *pricing.Store
	google      GoogleDeps
	chalky      *chalky.Client
	ocr         inbox.Extractor
	ocrQuota    inbox.Limiter
	corsOrigin  string
	// Shown on /privacy as the address for questions.
	privacyEmail string
	founderCode  string
	founderRL    *ipRateLimiter
	authRL       *ipRateLimiter
	contact      ContactSender
	resetMail    ResetMailer
	contactRL    *ipRateLimiter
}

func NewServer(pool *pgxpool.Pool, store *auth.Store, sync *syncengine.Store) *Server {
	return &Server{
		pool: pool, store: store, sync: sync,
		projects:    projects.NewStore(pool),
		recipes:     recipes.NewStore(pool),
		shopping:    shopping.NewStore(pool),
		requests:    requests.NewStore(pool),
		documents:   documents.NewStore(pool),
		tasks:       tasks.NewStore(pool),
		workouts:    workouts.NewStore(pool),
		pantry:      pantry.NewStore(pool),
		mealPlan:    mealplan.NewStore(pool),
		shopList:    shoplist.NewStore(pool),
		prefs:       prefs.NewStore(pool),
		health:      health.NewStore(pool),
		healthLogs:  healthlogs.NewStore(pool),
		entitlement: entitlement.NewStore(pool),
		pricing:     pricing.NewStore(pool),
		corsOrigin:  "*",
		authRL:      newIPRateLimiter(10, time.Minute),
		contactRL:   newIPRateLimiter(5, time.Hour),
		founderRL:   newIPRateLimiter(10, time.Hour),
	}
}

func (s *Server) WithPrivacyEmail(email string) *Server {
	s.privacyEmail = email
	return s
}

func (s *Server) WithCORSOrigin(origin string) *Server {
	s.corsOrigin = origin
	return s
}

// WithGoogle enables the Google Calendar OAuth routes. When left unset the
// /v1/google/* endpoints are not registered.
func (s *Server) WithGoogle(deps GoogleDeps) *Server {
	s.google = deps
	return s
}

func (s *Server) googleEnabled() bool {
	return s.google.OAuth != nil && s.google.Accounts != nil && len(s.google.Key) > 0
}

// WithChalky enables the Chalky assistant route. When left unset the
// /v1/chalky/chat endpoint is not registered.
func (s *Server) WithChalky(client *chalky.Client) *Server {
	s.chalky = client
	return s
}

func (s *Server) chalkyEnabled() bool {
	return s.chalky != nil
}

// WithInboxOCR enables the receipt-scan route. When left unset the
// /v1/inbox/ocr endpoint is not registered.
func (s *Server) WithInboxOCR(e inbox.Extractor) *Server {
	s.ocr = e
	return s
}

// WithOCRQuota limits receipt scans per household. When left unset scans are
// unlimited.
func (s *Server) WithOCRQuota(l inbox.Limiter) *Server {
	s.ocrQuota = l
	return s
}

func (s *Server) ocrEnabled() bool {
	return s.ocr != nil
}

func (s *Server) Router() http.Handler {
	r := chi.NewRouter()
	r.Use(middleware.RequestID)
	r.Use(middleware.RealIP)
	r.Use(middleware.Recoverer)
	r.Use(corsMiddleware(s.corsOrigin))

	r.Get("/healthz", s.handleLive)
	r.Get("/readyz", s.handleReady)
	r.Get("/", s.handleLandingPage)
	r.Get("/site.css", s.handleSiteCSS)
	r.Get("/mech-kit-lime.svg", serveSVG(mechSVG))
	r.Get("/favicon.svg", serveSVG(faviconSVG))
	r.Get("/app", func(w http.ResponseWriter, r *http.Request) {
		http.Redirect(w, r, "/app/", http.StatusMovedPermanently)
	})
	r.Get("/app/*", s.handleWebApp)
	r.Get("/invite", s.handleInvitePage)
	r.Get("/privacy", s.handlePrivacyPage)
	r.Get("/guide", s.handleGuidePage)
	r.Get("/delete-account", s.handleDeleteAccountPage)
	r.With(s.authRL.Middleware).Post("/delete-account", s.handleDeleteAccountForm)
	s.mountV1(r)
	return r
}

func (s *Server) requireAuth(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		header := r.Header.Get("Authorization")
		token, ok := strings.CutPrefix(header, "Bearer ")
		if !ok || token == "" {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}

		principal, err := s.store.Authenticate(r.Context(), token)
		if err != nil {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}

		ctx := context.WithValue(r.Context(), principalKey, principal)
		next.ServeHTTP(w, r.WithContext(ctx))
	})
}

func PrincipalFrom(ctx context.Context) (auth.Principal, bool) {
	p, ok := ctx.Value(principalKey).(auth.Principal)
	return p, ok
}

func (s *Server) handleLive(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, map[string]string{"status": "ok"})
}

func (s *Server) handleReady(w http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithTimeout(r.Context(), 2*time.Second)
	defer cancel()
	if err := s.pool.Ping(ctx); err != nil {
		writeJSON(w, http.StatusServiceUnavailable, map[string]string{"status": "db unavailable"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]string{"status": "ready"})
}

func writeJSON(w http.ResponseWriter, status int, body any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(body)
}

type ipRateLimiter struct {
	mu      sync.Mutex
	entries map[string]*rlEntry
	limit   int
	window  time.Duration

	nextSweep time.Time
}

type rlEntry struct {
	count int
	reset time.Time
}

func newIPRateLimiter(limit int, window time.Duration) *ipRateLimiter {
	return &ipRateLimiter{entries: make(map[string]*rlEntry), limit: limit, window: window}
}

func (l *ipRateLimiter) allow(ip string) bool {
	l.mu.Lock()
	defer l.mu.Unlock()
	now := time.Now()
	l.evictExpired(now)
	e, ok := l.entries[ip]
	if !ok || now.After(e.reset) {
		l.entries[ip] = &rlEntry{count: 1, reset: now.Add(l.window)}
		return true
	}
	if e.count >= l.limit {
		return false
	}
	e.count++
	return true
}

// evictExpired drops buckets whose window has closed so the map stays
// bounded by the number of clients seen in one window. At most one sweep
// runs per window. Callers must hold l.mu.
func (l *ipRateLimiter) evictExpired(now time.Time) {
	if now.Before(l.nextSweep) {
		return
	}
	for ip, e := range l.entries {
		if now.After(e.reset) {
			delete(l.entries, ip)
		}
	}
	l.nextSweep = now.Add(l.window)
}

func (l *ipRateLimiter) Middleware(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if !l.allow(clientIP(r.RemoteAddr)) {
			writeJSON(w, http.StatusTooManyRequests, map[string]string{"error": "rate limit exceeded"})
			return
		}
		next.ServeHTTP(w, r)
	})
}

// clientIP extracts the host from RemoteAddr. middleware.RealIP rewrites
// RemoteAddr to a bare IP (no port) when the request came through the reverse
// proxy, so a missing port is the normal production case, not an error.
func clientIP(remoteAddr string) string {
	if host, _, err := net.SplitHostPort(remoteAddr); err == nil {
		return host
	}
	return remoteAddr
}

func corsMiddleware(allowedOrigin string) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			w.Header().Set("Access-Control-Allow-Origin", allowedOrigin)
			w.Header().Set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
			w.Header().Set("Access-Control-Allow-Headers", "Authorization, Content-Type")
			if r.Method == http.MethodOptions {
				w.WriteHeader(http.StatusNoContent)
				return
			}
			next.ServeHTTP(w, r)
		})
	}
}
