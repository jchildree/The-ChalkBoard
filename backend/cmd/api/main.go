package main

import (
	"context"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/chalkboard/api/internal/auth"
	"github.com/chalkboard/api/internal/config"
	"github.com/chalkboard/api/internal/db"
	"github.com/chalkboard/api/internal/httpapi"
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

	pool, err := db.NewPool(ctx, cfg.DatabaseURL, cfg.DBAppRole)
	if err != nil {
		return err
	}
	defer pool.Close()

	store := auth.NewStore(pool)
	syncStore := syncengine.NewStore(pool)

	srv := &http.Server{
		Addr:              cfg.Addr,
		Handler:           httpapi.NewServer(pool, store, syncStore).Router(),
		ReadHeaderTimeout: 5 * time.Second,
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
