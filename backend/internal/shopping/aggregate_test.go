package shopping

import "testing"

func findItem(items []LineItem, name, unit string) (LineItem, bool) {
	for _, it := range items {
		if it.Name == name && it.Unit == unit {
			return it, true
		}
	}
	return LineItem{}, false
}

func findAisle(r Result, name string) (Aisle, bool) {
	for _, a := range r.Aisles {
		if a.Name == name {
			return a, true
		}
	}
	return Aisle{}, false
}

func TestAggregateSumSameUnit(t *testing.T) {
	aisles := ParseAisleConf("[Pantry]\nflour\n")
	sources := []Source{
		{CookSource: "@flour{200%g}", Scale: 1},
		{CookSource: "@flour{100%g}", Scale: 1},
	}
	r := Aggregate(sources, 1, aisles)
	pantry, ok := findAisle(r, "Pantry")
	if !ok {
		t.Fatalf("no Pantry aisle: %+v", r)
	}
	it, ok := findItem(pantry.Items, "flour", "g")
	if !ok || it.Quantity != 300 {
		t.Fatalf("flour g = %+v, want 300", it)
	}
}

func TestAggregateDifferentUnitsStaySeparate(t *testing.T) {
	aisles := ParseAisleConf("[Pantry]\nflour\n")
	sources := []Source{
		{CookSource: "@flour{200%g}", Scale: 1},
		{CookSource: "@flour{2%cup}", Scale: 1},
	}
	r := Aggregate(sources, 1, aisles)
	pantry, _ := findAisle(r, "Pantry")
	if len(pantry.Items) != 2 {
		t.Fatalf("expected 2 separate flour items, got %+v", pantry.Items)
	}
}

func TestAggregateScaleDoubles(t *testing.T) {
	aisles := ParseAisleConf("[Pantry]\nflour\n")
	sources := []Source{{CookSource: "@flour{200%g}", Scale: 2}}
	r := Aggregate(sources, 1, aisles)
	pantry, _ := findAisle(r, "Pantry")
	it, _ := findItem(pantry.Items, "flour", "g")
	if it.Quantity != 400 {
		t.Fatalf("scaled flour = %v, want 400", it.Quantity)
	}
	r2 := Aggregate([]Source{{CookSource: "@flour{200%g}", Scale: 1}}, 3, aisles)
	p2, _ := findAisle(r2, "Pantry")
	i2, _ := findItem(p2.Items, "flour", "g")
	if i2.Quantity != 600 {
		t.Fatalf("global-scaled flour = %v, want 600", i2.Quantity)
	}
}

func TestAggregateUnknownFallsBackToPantry(t *testing.T) {
	aisles := ParseAisleConf("[Pantry]\nflour\n")
	sources := []Source{{CookSource: "@dragonfruit{1}", Scale: 1}}
	r := Aggregate(sources, 1, aisles)
	if len(r.Ungrouped) != 0 {
		t.Fatalf("nothing should be ungrouped: %+v", r.Ungrouped)
	}
	pantry, ok := findAisle(r, "Pantry")
	if !ok {
		t.Fatalf("no Pantry aisle: %+v", r.Aisles)
	}
	if _, ok := findItem(pantry.Items, "dragonfruit", ""); !ok {
		t.Fatalf("dragonfruit not in Pantry: %+v", pantry.Items)
	}
}

func TestAggregateUnquantifiedCountsOnePerRecipe(t *testing.T) {
	aisles := ParseAisleConf("[Pantry]\nsalt\n")
	sources := []Source{
		{CookSource: "@salt{}", Scale: 2},
		{CookSource: "@salt{}", Scale: 3},
	}
	r := Aggregate(sources, 1, aisles)
	pantry, _ := findAisle(r, "Pantry")
	if len(pantry.Items) != 1 {
		t.Fatalf("salt should appear once, got %+v", pantry.Items)
	}
	if pantry.Items[0].Quantity != 2 {
		t.Fatalf("unquantified salt = %v, want 2", pantry.Items[0].Quantity)
	}
}

func TestAggregateEmptyArraysNotNil(t *testing.T) {
	r := Aggregate(nil, 1, nil)
	if r.Aisles == nil || r.Ungrouped == nil {
		t.Fatalf("output arrays must be non-nil: %+v", r)
	}
}

func TestAggregateMergesPluralNames(t *testing.T) {
	r := Aggregate([]Source{
		{CookSource: "@tomato{2}", Scale: 1},
		{CookSource: "@tomatoes{3}", Scale: 1},
	}, 1, nil)
	n := 0
	for _, a := range r.Aisles {
		n += len(a.Items)
	}
	if n != 1 {
		t.Fatalf("tomato/tomatoes should merge, got %+v", r.Aisles)
	}
}
