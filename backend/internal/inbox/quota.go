package inbox

import (
	"context"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

// Limiter reserves one receipt scan for a household or returns *QuotaError.
type Limiter interface {
	Take(ctx context.Context, householdID string) error
}

// QuotaError reports which limit was hit and when a slot frees up.
type QuotaError struct {
	Scope      string // "daily" or "weekly"
	RetryAfter time.Duration
}

func (e *QuotaError) Error() string {
	return fmt.Sprintf("%s receipt scan limit reached", e.Scope)
}

// Quota enforces per-household rolling daily and weekly scan limits.
type Quota struct {
	pool          *pgxpool.Pool
	daily, weekly int
}

func NewQuota(pool *pgxpool.Pool, daily, weekly int) *Quota {
	return &Quota{pool: pool, daily: daily, weekly: weekly}
}

const usageSQL = `
SELECT count(*) FILTER (WHERE used_at > now() - interval '1 day'),
       count(*),
       COALESCE(EXTRACT(EPOCH FROM (min(used_at) FILTER (WHERE used_at > now() - interval '1 day') + interval '1 day' - now())), 0)::bigint,
       COALESCE(EXTRACT(EPOCH FROM (min(used_at) + interval '7 days' - now())), 0)::bigint
FROM ocr_usage WHERE used_at > now() - interval '7 days'`

// Take records a scan attempt unless a limit is already reached. The advisory
// lock serializes concurrent scans for one household so the count is exact.
// A scan that fails upstream still counts; refund is not worth the complexity.
func (q *Quota) Take(ctx context.Context, householdID string) error {
	return db.WithHousehold(ctx, q.pool, householdID, func(tx pgx.Tx) error {
		if _, err := tx.Exec(ctx, "SELECT pg_advisory_xact_lock(hashtext($1))", householdID); err != nil {
			return err
		}
		var day, week, dayRetry, weekRetry int64
		if err := tx.QueryRow(ctx, usageSQL).Scan(&day, &week, &dayRetry, &weekRetry); err != nil {
			return err
		}
		if week >= int64(q.weekly) {
			return &QuotaError{Scope: "weekly", RetryAfter: time.Duration(weekRetry) * time.Second}
		}
		if day >= int64(q.daily) {
			return &QuotaError{Scope: "daily", RetryAfter: time.Duration(dayRetry) * time.Second}
		}
		if _, err := tx.Exec(ctx, "DELETE FROM ocr_usage WHERE used_at <= now() - interval '7 days'"); err != nil {
			return err
		}
		_, err := tx.Exec(ctx, "INSERT INTO ocr_usage (household_id) VALUES ($1)", householdID)
		return err
	})
}
