package shopping

import (
	"encoding/json"
	"os"
	"testing"

	"github.com/chalkboard/api/internal/recipes"
)

// Every ingredient in the bundled starter recipes must be matched by the
// dictionary, not left to the Pantry fallback, so a new seed recipe with an
// unknown ingredient fails here instead of silently landing in the wrong aisle.
func TestSeedIngredientsAreAllMatched(t *testing.T) {
	path := os.Getenv("SEED_RECIPES")
	if path == "" {
		path = "../../../android/app/src/main/assets/recipes_seed.json"
	}
	raw, err := os.ReadFile(path)
	if err != nil {
		t.Skipf("seed file not available: %v", err)
	}
	var seeds []struct {
		ID         string `json:"id"`
		CookSource string `json:"cookSource"`
	}
	if err := json.Unmarshal(raw, &seeds); err != nil {
		t.Fatalf("decode seeds: %v", err)
	}

	unmatched := map[string]bool{}
	for _, s := range seeds {
		parsed, err := recipes.Parse(s.CookSource)
		if err != nil {
			continue
		}
		for _, ing := range parsed.Ingredients {
			if _, ok := classify(ing.Name, nil); !ok {
				unmatched[ing.Name] = true
			}
		}
	}
	if len(unmatched) > 0 {
		t.Fatalf("ingredients with no dictionary match: %v", unmatched)
	}
}
