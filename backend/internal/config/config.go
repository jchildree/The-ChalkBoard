package config

import (
	"fmt"
	"os"
	"strconv"
	"time"

	"github.com/jackc/pgx/v5/pgconn"
)

// defaultDBPassword is the throwaway password .env.example ships for local
// development. Production refuses to start with it.
const defaultDBPassword = "chalkboard"

type Config struct {
	// Env is "production" (the default) or "development". Production refuses
	// to start with the permissive local-dev defaults (see validateProduction).
	Env         string
	Addr        string
	DatabaseURL string
	DBAppRole   string
	CORSOrigin  string

	GoogleClientID     string
	GoogleClientSecret string
	GoogleRedirectURL  string
	GoogleTokenKey     string
	GooglePollInterval time.Duration

	AnthropicApiKey string
	// AIRequestsPerHour caps Chalky chat + inbox OCR calls per household, so
	// one household cannot run up the Anthropic bill.
	AIRequestsPerHour int
}

func Load() (Config, error) {
	c := Config{
		Env:         getenv("APP_ENV", "production"),
		Addr:        getenv("API_ADDR", ":8080"),
		DatabaseURL: os.Getenv("DATABASE_URL"),
		DBAppRole:   getenv("DB_APP_ROLE", "chalkboard_app"),
		CORSOrigin:  os.Getenv("CORS_ORIGIN"),

		GoogleClientID:     os.Getenv("GOOGLE_CLIENT_ID"),
		GoogleClientSecret: os.Getenv("GOOGLE_CLIENT_SECRET"),
		GoogleRedirectURL:  os.Getenv("GOOGLE_REDIRECT_URL"),
		GoogleTokenKey:     os.Getenv("GOOGLE_TOKEN_KEY"),

		AnthropicApiKey: os.Getenv("ANTHROPIC_API_KEY"),
	}
	if c.DatabaseURL == "" {
		return Config{}, fmt.Errorf("DATABASE_URL is required")
	}

	interval, err := time.ParseDuration(getenv("GOOGLE_POLL_INTERVAL", "15m"))
	if err != nil {
		return Config{}, fmt.Errorf("invalid GOOGLE_POLL_INTERVAL: %w", err)
	}
	c.GooglePollInterval = interval

	perHour, err := strconv.Atoi(getenv("AI_REQUESTS_PER_HOUR", "60"))
	if err != nil || perHour < 1 {
		return Config{}, fmt.Errorf("AI_REQUESTS_PER_HOUR must be a positive integer")
	}
	c.AIRequestsPerHour = perHour

	switch c.Env {
	case "development":
		if c.CORSOrigin == "" {
			c.CORSOrigin = "*"
		}
	case "production":
		if err := c.validateProduction(); err != nil {
			return Config{}, err
		}
	default:
		return Config{}, fmt.Errorf("APP_ENV must be production or development, got %q", c.Env)
	}

	return c, nil
}

// validateProduction rejects the local-dev defaults so a real deploy cannot
// boot with an open CORS policy or the stock database password.
func (c Config) validateProduction() error {
	if c.CORSOrigin == "" || c.CORSOrigin == "*" {
		return fmt.Errorf("CORS_ORIGIN must name your frontend origin in production (got %q); set APP_ENV=development for local runs", c.CORSOrigin)
	}
	dbCfg, err := pgconn.ParseConfig(c.DatabaseURL)
	if err != nil {
		return fmt.Errorf("DATABASE_URL is invalid: %w", err)
	}
	if dbCfg.Password == "" || dbCfg.Password == defaultDBPassword {
		return fmt.Errorf("DATABASE_URL uses an empty or default password in production; set a strong POSTGRES_PASSWORD")
	}
	return nil
}

// GoogleEnabled reports whether the Google Calendar integration has enough
// config to run. When false the OAuth handlers and poll worker stay dormant.
func (c Config) GoogleEnabled() bool {
	return c.GoogleClientID != "" && c.GoogleClientSecret != "" &&
		c.GoogleRedirectURL != "" && c.GoogleTokenKey != ""
}

// ChalkyEnabled reports whether the Chalky assistant has enough config to run.
// When false the /v1/chalky/chat route stays unregistered.
func (c Config) ChalkyEnabled() bool {
	return c.AnthropicApiKey != ""
}

func getenv(key, fallback string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return fallback
}
