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

func TestParseReadsMixedFractionsAndRanges(t *testing.T) {
	src := "Mix @flour{1 1/2%cups}, @sugar{\u00bd%cup} and @eggs{2-3}.\n"
	p, err := Parse(src)
	if err != nil {
		t.Fatalf("Parse: %v", err)
	}
	want := map[string]float64{"flour": 1.5, "sugar": 0.5, "eggs": 3}
	for _, ing := range p.Ingredients {
		if ing.Quantity != want[ing.Name] {
			t.Errorf("%s qty = %v, want %v", ing.Name, ing.Quantity, want[ing.Name])
		}
	}
}

func TestParseStepPartsKeepAmounts(t *testing.T) {
	p, err := Parse("Add @flour{2%cups} and stir ~{5%minutes}.\n\nServe.\n")
	if err != nil {
		t.Fatalf("Parse: %v", err)
	}
	if len(p.StepParts) != len(p.Steps) || len(p.Steps) != 2 {
		t.Fatalf("parts %d steps %d, want 2 each", len(p.StepParts), len(p.Steps))
	}
	var flour *StepPart
	for i := range p.StepParts[0] {
		if p.StepParts[0][i].Kind == "ingredient" {
			flour = &p.StepParts[0][i]
		}
	}
	if flour == nil || flour.Text != "flour" || flour.Quantity != 2 || flour.Unit != "cups" {
		t.Fatalf("flour part = %+v", flour)
	}
}

func TestSynthesizeMixedFraction(t *testing.T) {
	p, err := Parse(SynthesizeCookSource("1 1/2 cups flour\n\u00bd tsp salt", ""))
	if err != nil {
		t.Fatalf("Parse: %v", err)
	}
	if len(p.Ingredients) != 2 || p.Ingredients[0].Name != "flour" || p.Ingredients[0].Quantity != 1.5 ||
		p.Ingredients[1].Name != "salt" || p.Ingredients[1].Quantity != 0.5 {
		t.Fatalf("ingredients = %+v", p.Ingredients)
	}
}
