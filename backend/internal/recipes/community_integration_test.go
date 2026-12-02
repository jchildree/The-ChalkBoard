package recipes

import (
	"context"
	"os"
	"testing"

	"github.com/chalkboard/api/internal/db"
)

// TestIntegrationListCommunitySeeds proves the 0019 seed rows (household_id
// NULL) are readable by the app role through ListCommunity.
func TestIntegrationListCommunitySeeds(t *testing.T) {
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set; skipping integration test")
	}
	ctx := context.Background()
	if err := db.Migrate(ctx, url); err != nil {
		t.Fatalf("Migrate: %v", err)
	}
	pool, err := db.NewPool(ctx, url, "chalkboard_app")
	if err != nil {
		t.Fatalf("NewPool: %v", err)
	}
	t.Cleanup(pool.Close)

	// Any household may browse the catalog; this one owns no recipes.
	const householdID = "00000000-0000-0000-0000-00000000c0de"
	store := NewStore(pool)

	list, _, err := store.ListCommunity(ctx, householdID, "creamy mushroom", "", "", "", "", 20)
	if err != nil {
		t.Fatalf("ListCommunity: %v", err)
	}
	if len(list) == 0 {
		t.Fatal("expected the seeded mushroom soup recipe in the community list")
	}

	firstPage, cursor, err := store.ListCommunity(ctx, householdID, "", "", "", "", "", 2)
	if err != nil {
		t.Fatalf("ListCommunity page 1: %v", err)
	}
	if len(firstPage) != 2 || cursor == "" {
		t.Fatalf("page 1: got %d recipes, cursor %q; want 2 and a cursor", len(firstPage), cursor)
	}
	secondPage, _, err := store.ListCommunity(ctx, householdID, "", "", "", "", cursor, 2)
	if err != nil {
		t.Fatalf("ListCommunity page 2: %v", err)
	}
	for _, rc := range secondPage {
		for _, seen := range firstPage {
			if rc.ID == seen.ID {
				t.Fatalf("recipe %s appears on both pages", rc.ID)
			}
		}
	}
}
