package db

import (
	"context"
	"os"
	"testing"
	"time"

	"github.com/jackc/pgx/v5"
)

func TestWithHouseholdRunsOneHouseholdAtATime(t *testing.T) {
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set; skipping integration test")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	pool, err := NewPool(ctx, url, "chalkboard_app")
	if err != nil {
		t.Fatalf("NewPool: %v", err)
	}
	defer pool.Close()

	const mine = "11111111-1111-1111-1111-111111111111"
	const other = "22222222-2222-2222-2222-222222222222"

	inside, release := make(chan struct{}), make(chan struct{})
	first := make(chan error, 1)
	go func() {
		first <- WithHousehold(ctx, pool, mine, func(pgx.Tx) error {
			close(inside)
			<-release
			return nil
		})
	}()
	<-inside

	second := make(chan error, 1)
	go func() {
		second <- WithHousehold(ctx, pool, mine, func(pgx.Tx) error { return nil })
	}()

	// Another household is not held up.
	if err := WithHousehold(ctx, pool, other, func(pgx.Tx) error { return nil }); err != nil {
		t.Fatalf("other household: %v", err)
	}
	select {
	case err := <-second:
		t.Fatalf("same household did not wait for the open transaction (err %v)", err)
	case <-time.After(300 * time.Millisecond):
	}

	close(release)
	if err := <-first; err != nil {
		t.Fatalf("first: %v", err)
	}
	if err := <-second; err != nil {
		t.Fatalf("second: %v", err)
	}
}
