package main

import (
	"context"
	"encoding/base64"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/chalkboard/api/internal/auth"
	"github.com/chalkboard/api/internal/chalky"
	"github.com/chalkboard/api/internal/config"
	"github.com/chalkboard/api/internal/db"
	"github.com/chalkboard/api/internal/entitlement"
	"github.com/chalkboard/api/internal/google"
	"github.com/chalkboard/api/internal/httpapi"
	"github.com/chalkboard/api/internal/inbox"
	"github.com/chalkboard/api/internal/mail"
	"github.com/chalkboard/api/internal/recipes"
	"github.com/chalkboard/api/internal/syncengine"
)

func main() {
	if err := run(); err != nil {
		log.Fatal(err)
	}
}

func run() error {
	cfg, err := config.Load()
	if err != nil {
		return err
	}

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	if err := db.Migrate(ctx, cfg.DatabaseURL); err != nil {
		return err
	}

	if err := recipes.BackfillCookSource(ctx, cfg.DatabaseURL); err != nil {
		return err
	}

	if err := recipes.BackfillTags(ctx, cfg.DatabaseURL); err != nil {
		log.Printf("recipe tag backfill: %v", err)
	}

	pool, err := db.NewPool(ctx, cfg.DatabaseURL, cfg.DBAppRole)
	if err != nil {
		return err
	}
	defer pool.Close()

	store := auth.NewStore(pool)
	syncStore := syncengine.NewStore(pool)

	apiServer := httpapi.NewServer(pool, store, syncStore).WithCORSOrigin(cfg.CORSOrigin).WithPrivacyEmail(cfg.PrivacyEmail).WithFounderCode(cfg.FounderCode)

	if cfg.GoogleEnabled() {
		key := []byte(cfg.GoogleTokenKey)
		if len(key) != 32 {
			return errors.New("GOOGLE_TOKEN_KEY must be exactly 32 bytes")
		}
		accounts := google.NewStore(pool)
		oauthCfg := google.OAuthConfig(cfg.GoogleClientID, cfg.GoogleClientSecret, cfg.GoogleRedirectURL)
		apiServer.WithGoogle(httpapi.GoogleDeps{OAuth: oauthCfg, Accounts: accounts, Key: key})

		poller := google.NewPoller(accounts, syncStore, oauthCfg, key, cfg.GooglePollInterval)
		go poller.Run(ctx)
		log.Printf("google calendar poll worker started (interval %s)", cfg.GooglePollInterval)
	}

	if cfg.MailEnabled() {
		apiServer.WithPasswordReset(func(to, subject, body string) error {
			return mail.SMTP{
				Host: cfg.SMTPHost, Port: cfg.SMTPPort, User: cfg.SMTPUser, Password: cfg.SMTPPassword, To: to,
			}.Send(cfg.SMTPUser, subject, body)
		})
	} else {
		log.Print("SMTP is not set: password reset by email is off")
	}

	if cfg.ContactEnabled() {
		apiServer.WithContact(mail.SMTP{
			Host: cfg.SMTPHost, Port: cfg.SMTPPort, User: cfg.SMTPUser,
			Password: cfg.SMTPPassword, To: cfg.ContactTo,
		}.Send)
		log.Printf("contact form email enabled")
	}

	if cfg.ChalkyEnabled() {
		apiServer.WithChalky(chalky.NewClient(cfg.AnthropicApiKey))
		apiServer.WithInboxOCR(inbox.NewExtractor(cfg.AnthropicApiKey))
		apiServer.WithOCRQuota(inbox.NewQuota(pool, cfg.OCRDailyLimit, cfg.OCRWeeklyLimit))
		log.Printf("chalky assistant + inbox OCR enabled")
	}

	if cfg.GooglePlayKeyBase64 != "" {
		keyJSON, err := base64.StdEncoding.DecodeString(cfg.GooglePlayKeyBase64)
		if err != nil {
			return errors.New("GOOGLE_PLAY_KEY_BASE64 is not valid base64")
		}
		verify, err := entitlement.NewPlayVerifier(ctx, keyJSON, cfg.PlayPackage)
		if err != nil {
			return err
		}
		apiServer.WithPlayVerifier(verify)
		log.Printf("google play purchase checks enabled for %s", cfg.PlayPackage)
	}

	srv := &http.Server{
		Addr:              cfg.Addr,
		Handler:           apiServer.Router(),
		ReadHeaderTimeout: 5 * time.Second,
		WriteTimeout:      15 * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	go func() {
		log.Printf("api listening on %s", cfg.Addr)
		if err := srv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Printf("server error: %v", err)
			stop()
		}
	}()

	<-ctx.Done()

	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	return srv.Shutdown(shutdownCtx)
}
