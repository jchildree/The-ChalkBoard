package recipes

import "testing"

func TestParseExtractsStructure(t *testing.T) {
	src := ">> servings: 4\nBeat @egg{2} into @flour{200%g} in a #bowl{}.\n\nRest for ~{10%min}."
	p, err := Parse(src)
	if err != nil {
		t.Fatalf("Parse: %v", err)
	}

	byName := map[string]ParsedIngredient{}
	for _, ing := range p.Ingredients {
		byName[ing.Name] = ing
	}
	egg, ok := byName["egg"]
	if !ok || egg.Quantity != 2 {
		t.Fatalf("egg qty = %+v, want 2", egg)
	}
	flour, ok := byName["flour"]
	if !ok || flour.Quantity != 200 || flour.Unit != "g" {
		t.Fatalf("flour = %+v, want qty 200 unit g", flour)
	}

	if len(p.Cookware) != 1 || p.Cookware[0].Name != "bowl" {
		t.Fatalf("cookware = %+v, want bowl", p.Cookware)
	}

	if len(p.Timers) != 1 || p.Timers[0].Seconds != 600 {
		t.Fatalf("timers = %+v, want seconds 600", p.Timers)
	}

	if p.Servings != 4 {
		t.Fatalf("servings = %d, want 4", p.Servings)
	}

	if len(p.Steps) == 0 {
		t.Fatal("expected non-empty steps")
	}
}

func TestParseNonNilSlices(t *testing.T) {
	p, _ := Parse("")
	if p.Ingredients == nil || p.Cookware == nil || p.Timers == nil || p.Steps == nil || p.Metadata == nil {
		t.Fatalf("parse must return non-nil slices/map: %+v", p)
	}
}

func TestSynthesizeRoundTrip(t *testing.T) {
	src := SynthesizeCookSource("2 cup flour\nsalt", "")
	p, err := Parse(src)
	if err != nil {
		t.Fatalf("Parse synthesized: %v; src=%q", err, src)
	}

	byName := map[string]ParsedIngredient{}
	for _, ing := range p.Ingredients {
		byName[ing.Name] = ing
	}
	flour, ok := byName["flour"]
	if !ok || flour.Quantity != 2 || flour.Unit != "cup" {
		t.Fatalf("flour = %+v, want qty 2 unit cup; src=%q", flour, src)
	}
	if _, ok := byName["salt"]; !ok {
		t.Fatalf("salt ingredient missing; ingredients=%+v; src=%q", p.Ingredients, src)
	}
}
