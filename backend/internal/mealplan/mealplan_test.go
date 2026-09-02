package mealplan

import (
	"testing"

	"github.com/chalkboard/api/internal/shopping"
)

func TestShoppingListAggregation(t *testing.T) {
	pasta := shopping.Source{
		CookSource: `>> servings: 2
@flour{200%g}
@olive oil{2%tbsp}
`,
		Scale: 2,
	}
	sauce := shopping.Source{
		CookSource: `>> servings: 2
@olive oil{1%tbsp}
@garlic{3%cloves}
`,
		Scale: 2,
	}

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
	want := (2.0/2)*2 + (1.0/2)*2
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
