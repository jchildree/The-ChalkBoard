package httpapi

import (
	"encoding/json"
	"errors"
	"log"
	"net/http"
	"strings"

	"github.com/go-chi/chi/v5"
	"github.com/jackc/pgx/v5/pgconn"

	"github.com/chalkboard/api/internal/auth"
)

const maxBodyBytes = 1 << 20 // 1 MiB
const minPasswordLen = 8
const maxFieldLen = 255

// uniqueViolation is the Postgres SQLSTATE for a unique constraint violation.
const uniqueViolation = "23505"

// sessionResponse is the shape returned by sign-up, login, and accept-invite.
type sessionResponse struct {
	Token       string `json:"token"`
	UserID      string `json:"user_id"`
	HouseholdID string `json:"household_id"`
}

type signupRequest struct {
	HouseholdName string `json:"household_name"`
	Email         string `json:"email"`
	DisplayName   string `json:"display_name"`
	Password      string `json:"password"`
}

type loginRequest struct {
	Email    string `json:"email"`
	Password string `json:"password"`
}

type createInviteRequest struct {
	Email string `json:"email"`
	Role  string `json:"role"`
}

type inviteResponse struct {
	ID   string `json:"id"`
	Code string `json:"code"`
}

type acceptInviteRequest struct {
	Code        string `json:"code"`
	Email       string `json:"email"`
	DisplayName string `json:"display_name"`
	Password    string `json:"password"`
}

// mountV1 wires the /v1 auth and invite endpoints onto the router.
func (s *Server) mountV1(r chi.Router) {
	r.Route("/v1", func(r chi.Router) {
		r.With(s.authRL.Middleware).Post("/households", s.handleSignup)
		r.With(s.authRL.Middleware).Post("/auth/login", s.handleLogin)
		r.With(s.authRL.Middleware).Post("/invites/accept", s.handleAcceptInvite)
		r.With(s.authRL.Middleware).Post("/auth/forgot", s.handleForgotPassword)
		r.With(s.authRL.Middleware).Post("/auth/reset", s.handleResetPassword)

		r.Group(func(r chi.Router) {
			r.Use(s.requireAuth)
			r.Post("/auth/logout", s.handleLogout)
			r.With(s.requireRole("admin")).Post("/invites", s.handleCreateInvite)
			r.With(s.requireRole("admin")).Get("/invites", s.handleListInvites)
			r.With(s.requireRole("admin")).Delete("/invites/{id}", s.handleRevokeInvite)
			r.With(s.requireRole("admin")).Patch("/household", s.handleRenameHousehold)
			r.With(s.requireRole("adult")).Get("/household/members", s.handleListMembers)
			r.With(s.requireRole("admin")).Patch("/household/members/{id}", s.handleSetMemberRole)
			r.With(s.requireRole("admin")).Delete("/household/members/{id}", s.handleRemoveMember)
			r.With(s.requireRole("admin")).Put("/household/members/{id}/password", s.handleSetMemberPassword)
			r.With(s.requireRole("admin")).Put("/household/members/{id}/name", s.handleSetMemberName)

			// Kids keep: sync, calendar, projects, requests, health, me, entitlement.
			r.Post("/sync", s.handleSync)
			r.Post("/calendar/sync", s.handleCalendarSync)
			r.Post("/projects/sync", s.handleProjectsSync)
			r.Post("/requests/sync", s.handleRequestsSync)
			r.Post("/tasks/sync", s.handleTasksSync)
			r.Post("/workouts/sync", s.handleWorkoutsSync)
			r.Post("/pantry/sync", s.handlePantrySync)
			r.Post("/health/logs/sync", s.handleHealthLogsSync)
			r.Post("/health/steps", s.handleHealthStepsUpsert)
			r.Get("/health/steps", s.handleHealthStepsList)
			r.Get("/me", s.handleMe)
			r.Get("/me/households", s.handleMyHouseholds)
			r.With(s.authRL.Middleware).Post("/me/households/join", s.handleJoinHousehold)
			r.Post("/me/households/switch", s.handleSwitchHousehold)
			r.With(s.authRL.Middleware).Post("/me/delete", s.handleDeleteAccount)
			r.With(s.contactRL.Middleware, slowRoute).Post("/contact", s.handleContact)
			r.Get("/entitlement", s.handleEntitlementGet)
			r.With(s.requireRole("admin")).Post("/entitlement/verify", s.handleEntitlementVerify)
			r.With(s.requireRole("admin"), s.founderRL.Middleware).Post("/entitlement/founder", s.handleFounderRedeem)

			r.Group(func(r chi.Router) {
				r.Use(s.requireRole("adult"))
				r.Post("/recipes/sync", s.handleRecipesSync)
				r.Post("/documents/sync", s.handleDocumentsSync)
				r.Put("/documents/files/{id}", s.handleDocumentFileUpload)
				r.Get("/documents/files/{id}", s.handleDocumentFileDownload)
				r.Post("/recipes/dedup-check", s.handleDedupCheck)
				r.With(slowRoute).Post("/recipes/import", s.handleImportRecipe)
				r.Get("/recipes/community", s.handleListCommunity)
				r.Post("/recipes/community", s.handlePublishCommunity)
				r.Post("/recipes/community/{id}/flag", s.handleFlagCommunity)
				r.Post("/recipes/community/{id}/clone", s.handleCloneRecipe)
				r.With(slowRoute).Get("/recipes/export.pdf", s.handleExportPDF)
				r.Post("/shopping/aggregate", s.handleShoppingAggregate)
				r.Get("/shopping/aisles", s.handleGetAisles)
				r.Put("/shopping/aisles", s.handlePutAisles)
				r.Post("/shopping/aisles/learn", s.handleLearnAisle)
				r.Post("/household/allergens/sync", s.handleAllergensSync)
				r.Post("/household/favorites/sync", s.handleFavoritesSync)
				r.Post("/prices", s.handlePricesRecord)
				r.Get("/prices", s.handlePricesList)
				r.Get("/meal-plan/sync", s.handleMealPlanSyncGet)
				r.Post("/meal-plan/sync", s.handleMealPlanSyncPost)
				r.Post("/meal-plan/shopping-list", s.handleMealPlanShoppingList)
				r.Post("/shopping/list/sync", s.handleShopListSync)

				if s.googleEnabled() {
					r.Get("/google/connect-url", s.handleGoogleConnectURL)
					r.Get("/google/status", s.handleGoogleStatus)
				}

				if s.chalkyEnabled() {
					r.With(slowRoute).Post("/chalky/chat", s.handleChalkyChat)
				}

				if s.ocrEnabled() {
					r.With(slowRoute).Post("/inbox/ocr", s.handleInboxOCR)
				}
			})
		})

		if s.googleEnabled() {
			r.Get("/google/callback", s.handleGoogleCallback)
		}
	})
}

// decodeJSON reads a size-limited JSON body into dst. It returns false and
// writes a 400 with a fixed message when the body is malformed.
func decodeJSON(w http.ResponseWriter, r *http.Request, dst any) bool {
	return decodeJSONUpTo(w, r, dst, maxBodyBytes)
}

// decodeJSONUpTo is decodeJSON for the few routes that carry more than maxBodyBytes.
func decodeJSONUpTo(w http.ResponseWriter, r *http.Request, dst any, limit int64) bool {
	r.Body = http.MaxBytesReader(w, r.Body, limit)
	if err := json.NewDecoder(r.Body).Decode(dst); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid request body"})
		return false
	}
	return true
}

// isUniqueViolation reports whether err is (or wraps) a Postgres unique
// constraint violation.
func isUniqueViolation(err error) bool {
	var pgErr *pgconn.PgError
	return errors.As(err, &pgErr) && pgErr.Code == uniqueViolation
}

func (s *Server) handleSignup(w http.ResponseWriter, r *http.Request) {
	var req signupRequest
	if !decodeJSON(w, r, &req) {
		return
	}

	householdName := strings.TrimSpace(req.HouseholdName)
	email := strings.TrimSpace(req.Email)
	displayName := strings.TrimSpace(req.DisplayName)
	password := req.Password

	if householdName == "" || email == "" || displayName == "" || password == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "all fields are required"})
		return
	}
	if len(householdName) > maxFieldLen || len(email) > maxFieldLen || len(displayName) > maxFieldLen {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "field too long"})
		return
	}
	if len(password) < minPasswordLen {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "password too short"})
		return
	}
	if !strings.Contains(email, "@") || strings.HasSuffix(strings.ToLower(email), auth.KidSuffix) {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "a valid email is required"})
		return
	}

	sess, err := s.store.Signup(r.Context(), householdName, email, displayName, password)
	if err != nil {
		if isUniqueViolation(err) {
			writeJSON(w, http.StatusConflict, map[string]string{"error": "email already registered"})
			return
		}
		log.Printf("signup: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusCreated, sessionResponse{
		Token:       sess.Token,
		UserID:      sess.UserID,
		HouseholdID: sess.HouseholdID,
	})
}

func (s *Server) handleLogin(w http.ResponseWriter, r *http.Request) {
	var req loginRequest
	if !decodeJSON(w, r, &req) {
		return
	}

	email, idOK := auth.Identifier(req.Email)
	password := req.Password
	if !idOK || email == "" || password == "" {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "invalid credentials"})
		return
	}

	sess, err := s.store.Login(r.Context(), email, password)
	if err != nil {
		if errors.Is(err, auth.ErrInvalidCredentials) {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "invalid credentials"})
			return
		}
		log.Printf("login: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusOK, sessionResponse{
		Token:       sess.Token,
		UserID:      sess.UserID,
		HouseholdID: sess.HouseholdID,
	})
}

func (s *Server) handleLogout(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	token, _ := strings.CutPrefix(r.Header.Get("Authorization"), "Bearer ")
	if err := s.store.Logout(r.Context(), principal.HouseholdID, token); err != nil {
		log.Printf("logout: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	w.WriteHeader(http.StatusNoContent)
}

func (s *Server) handleCreateInvite(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req createInviteRequest
	if !decodeJSON(w, r, &req) {
		return
	}

	email := strings.TrimSpace(req.Email)
	role := strings.TrimSpace(req.Role)
	if len(email) > maxFieldLen {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "field too long"})
		return
	}
	if role == "" {
		role = "adult"
	}
	if role != "adult" && role != "kid" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid role"})
		return
	}

	inv, err := s.store.CreateInvite(r.Context(), principal.HouseholdID, email, role)
	if err != nil {
		log.Printf("create invite: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusCreated, inviteResponse{ID: inv.ID, Code: inv.Code})
}

func (s *Server) handleAcceptInvite(w http.ResponseWriter, r *http.Request) {
	var req acceptInviteRequest
	if !decodeJSON(w, r, &req) {
		return
	}

	code := strings.TrimSpace(req.Code)
	email, idOK := auth.Identifier(req.Email)
	displayName := strings.TrimSpace(req.DisplayName)
	password := req.Password

	if !idOK {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "use an email, or a 3-32 character username (letters, numbers, . _ -)"})
		return
	}
	if code == "" || email == "" || displayName == "" || password == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "all fields are required"})
		return
	}
	if len(code) > maxFieldLen || len(email) > maxFieldLen || len(displayName) > maxFieldLen {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "field too long"})
		return
	}
	if len(password) < minPasswordLen {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "password too short"})
		return
	}

	sess, err := s.store.AcceptInvite(r.Context(), code, email, displayName, password)
	if err != nil {
		// A duplicate-email error is both a 23505 PgError and ErrInvite, so
		// the unique-violation check must precede the generic ErrInvite
		// branch for 409 to win over 400.
		if isUniqueViolation(err) {
			writeJSON(w, http.StatusConflict, map[string]string{"error": "email already registered"})
			return
		}
		if errors.Is(err, auth.ErrInvite) {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid or expired invite"})
			return
		}
		log.Printf("accept invite: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusCreated, sessionResponse{
		Token:       sess.Token,
		UserID:      sess.UserID,
		HouseholdID: sess.HouseholdID,
	})
}
