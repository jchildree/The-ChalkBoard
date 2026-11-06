package config

import (
	"strings"
	"testing"
)

const strongURL = "postgres://chalkboard:s3cret-long-pass@db:5432/chalkboard?sslmode=disable"

// setEnv clears every variable Load reads, then applies vars.
func setEnv(t *testing.T, vars map[string]string) {
	t.Helper()
	for _, k := range []string{
		"APP_ENV", "API_ADDR", "DATABASE_URL", "DB_APP_ROLE", "CORS_ORIGIN",
		"GOOGLE_POLL_INTERVAL", "AI_REQUESTS_PER_HOUR", "PGPASSWORD",
	} {
		t.Setenv(k, "")
	}
	for k, v := range vars {
		t.Setenv(k, v)
	}
}

func TestLoadProductionRejectsDevDefaults(t *testing.T) {
	cases := []struct {
		name    string
		vars    map[string]string
		wantErr string
	}{
		{"cors unset", map[string]string{"DATABASE_URL": strongURL}, "CORS_ORIGIN"},
		{"cors wildcard", map[string]string{"DATABASE_URL": strongURL, "CORS_ORIGIN": "*"}, "CORS_ORIGIN"},
		{"default password", map[string]string{
			"DATABASE_URL": "postgres://chalkboard:chalkboard@db:5432/chalkboard",
			"CORS_ORIGIN":  "https://app.example.com",
		}, "password"},
		{"empty password", map[string]string{
			"DATABASE_URL": "postgres://chalkboard@db:5432/chalkboard",
			"CORS_ORIGIN":  "https://app.example.com",
		}, "password"},
		{"default password keyword DSN", map[string]string{
			"DATABASE_URL": "host=db user=chalkboard password=chalkboard dbname=chalkboard",
			"CORS_ORIGIN":  "https://app.example.com",
		}, "password"},
		{"unknown env", map[string]string{"APP_ENV": "staging", "DATABASE_URL": strongURL}, "APP_ENV"},
		{"bad AI limit", map[string]string{
			"APP_ENV": "development", "DATABASE_URL": strongURL, "AI_REQUESTS_PER_HOUR": "0",
		}, "AI_REQUESTS_PER_HOUR"},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			setEnv(t, tc.vars)
			_, err := Load()
			if err == nil || !strings.Contains(err.Error(), tc.wantErr) {
				t.Fatalf("Load() error = %v, want one mentioning %q", err, tc.wantErr)
			}
		})
	}
}

func TestLoadProductionAcceptsHardenedConfig(t *testing.T) {
	setEnv(t, map[string]string{
		"DATABASE_URL": strongURL,
		"CORS_ORIGIN":  "https://app.example.com",
	})
	c, err := Load()
	if err != nil {
		t.Fatalf("Load() error = %v", err)
	}
	if c.Env != "production" || c.AIRequestsPerHour != 60 {
		t.Fatalf("got Env=%q AIRequestsPerHour=%d, want production and 60", c.Env, c.AIRequestsPerHour)
	}
}

func TestLoadDevelopmentKeepsLocalDefaults(t *testing.T) {
	setEnv(t, map[string]string{
		"APP_ENV":      "development",
		"DATABASE_URL": "postgres://chalkboard:chalkboard@db:5432/chalkboard",
	})
	c, err := Load()
	if err != nil {
		t.Fatalf("Load() error = %v", err)
	}
	if c.CORSOrigin != "*" {
		t.Fatalf("CORSOrigin = %q, want * in development", c.CORSOrigin)
	}
}
