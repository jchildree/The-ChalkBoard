package config

import (
	"fmt"
	"os"
	"strconv"
	"time"
)

type Config struct {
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

	GooglePlayKeyBase64 string
	PlayPackage         string

	SMTPHost     string
	SMTPPort     string
	SMTPUser     string
	SMTPPassword string
	ContactTo    string
	PrivacyEmail string
	FounderCode  string

	OCRDailyLimit  int
	OCRWeeklyLimit int
}

func Load() (Config, error) {
	c := Config{
		Addr:        getenv("API_ADDR", ":8080"),
		DatabaseURL: os.Getenv("DATABASE_URL"),
		DBAppRole:   getenv("DB_APP_ROLE", "chalkboard_app"),
		CORSOrigin:  getenv("CORS_ORIGIN", "*"),

		GoogleClientID:     os.Getenv("GOOGLE_CLIENT_ID"),
		GoogleClientSecret: os.Getenv("GOOGLE_CLIENT_SECRET"),
		GoogleRedirectURL:  os.Getenv("GOOGLE_REDIRECT_URL"),
		GoogleTokenKey:     os.Getenv("GOOGLE_TOKEN_KEY"),

		AnthropicApiKey: os.Getenv("ANTHROPIC_API_KEY"),

		GooglePlayKeyBase64: os.Getenv("GOOGLE_PLAY_KEY_BASE64"),
		PlayPackage:         getenv("PLAY_PACKAGE", "org.greensidegaming.chalkboard"),

		SMTPHost:     os.Getenv("SMTP_HOST"),
		SMTPPort:     getenv("SMTP_PORT", "587"),
		SMTPUser:     os.Getenv("SMTP_USER"),
		SMTPPassword: os.Getenv("SMTP_PASSWORD"),
		ContactTo:    os.Getenv("CONTACT_TO"),
		PrivacyEmail: os.Getenv("PRIVACY_EMAIL"),
		FounderCode:  os.Getenv("FOUNDER_CODE"),
	}
	if c.DatabaseURL == "" {
		return Config{}, fmt.Errorf("DATABASE_URL is required")
	}

	interval, err := time.ParseDuration(getenv("GOOGLE_POLL_INTERVAL", "15m"))
	if err != nil {
		return Config{}, fmt.Errorf("invalid GOOGLE_POLL_INTERVAL: %w", err)
	}
	c.GooglePollInterval = interval

	if c.OCRDailyLimit, err = getenvInt("OCR_DAILY_LIMIT", 5); err != nil {
		return Config{}, err
	}
	if c.OCRWeeklyLimit, err = getenvInt("OCR_WEEKLY_LIMIT", 15); err != nil {
		return Config{}, err
	}

	return c, nil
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

// MailEnabled reports whether the server can send email, which password reset needs.
func (c Config) MailEnabled() bool {
	return c.SMTPHost != "" && c.SMTPUser != "" && c.SMTPPassword != ""
}

// ContactEnabled reports whether the contact form can send email.
func (c Config) ContactEnabled() bool {
	return c.SMTPHost != "" && c.SMTPUser != "" && c.SMTPPassword != "" && c.ContactTo != ""
}

func getenvInt(key string, fallback int) (int, error) {
	v := os.Getenv(key)
	if v == "" {
		return fallback, nil
	}
	n, err := strconv.Atoi(v)
	if err != nil || n < 1 {
		return 0, fmt.Errorf("invalid %s: must be a positive integer", key)
	}
	return n, nil
}

func getenv(key, fallback string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return fallback
}
