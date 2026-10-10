package mealplan

import (
	"testing"

	"github.com/chalkboard/api/internal/shopping"
)

func TestShoppingListAggregation(t *testing.T) {
	// Both recipes serve 2; planning each for 4 doubles every quantity.
	pasta := SourceFor(`>> servings: 2
@flour{200%g}
@olive oil{2%tbsp}
`, 4)
	sauce := SourceFor(`>> servings: 2
@olive oil{1%tbsp}
@garlic{3%cloves}
`, 4)

	result := shopping.Aggregate([]shopping.Source{pasta, sauce}, 1, map[string]string{})

	allItems := result.Ungrouped
	for _, a := range result.Aisles {
		allItems = append(allItems, a.Items...)
	}

	byName := make(map[string]float64)
	for _, item := range allItems {
		byName[item.Name] += item.Quantity
	}

	got, ok := byName["olive oil"]
	if !ok {
		t.Fatal("expected olive oil in aggregated list")
	}
	want := (2.0 + 1.0) * 4 / 2
	if got != want {
		t.Errorf("olive oil quantity: got %v, want %v", got, want)
	}

	if _, ok := byName["flour"]; !ok {
		t.Error("expected flour in aggregated list")
	}
	if _, ok := byName["garlic"]; !ok {
		t.Error("expected garlic in aggregated list")
	}
}

func TestSourceForScale(t *testing.T) {
	cases := []struct {
		name     string
		source   string
		servings int
		want     float64
	}{
		{"scales up", ">> servings: 2\n@rice{1%cup}\n", 6, 3},
		{"scales down", ">> servings: 4\n@rice{1%cup}\n", 2, 0.5},
		{"no servings header", "@rice{1%cup}\n", 6, 1},
		{"zero planned servings", ">> servings: 2\n@rice{1%cup}\n", 0, 1},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if got := SourceFor(tc.source, tc.servings).Scale; got != tc.want {
				t.Errorf("scale = %v, want %v", got, tc.want)
			}
		})
	}
}

func TestShoppingListAggregationSameUnitSummed(t *testing.T) {
	s1 := shopping.Source{
		CookSource: `>> servings: 1
@sugar{100%g}
`,
		Scale: 1,
	}
	s2 := shopping.Source{
		CookSource: `>> servings: 1
@sugar{50%g}
`,
		Scale: 1,
	}

	result := shopping.Aggregate([]shopping.Source{s1, s2}, 1, map[string]string{})

	allItems := result.Ungrouped
	for _, a := range result.Aisles {
		allItems = append(allItems, a.Items...)
	}

	var sugarQty float64
	found := false
	for _, item := range allItems {
		if item.Name == "sugar" && item.Unit == "g" {
			sugarQty = item.Quantity
			found = true
		}
	}
	if !found {
		t.Fatal("expected sugar in aggregated list")
	}
	if sugarQty != 150 {
		t.Errorf("sugar quantity: got %v, want 150", sugarQty)
	}
}
