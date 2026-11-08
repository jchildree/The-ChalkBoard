package shopping

import "testing"

func TestCategoryForSeedIngredients(t *testing.T) {
	cases := map[string]string{
		"diced tomato":            "Pantry",
		"crushed tomatoes":        "Pantry",
		"large tomatoes":          "Produce",
		"cherry tomatoes":         "Produce",
		"fresh basil":             "Produce",
		"fresh chives":            "Produce",
		"garlic clove":            "Produce",
		"garlic powder":           "Spices",
		"sour cream":              "Dairy",
		"corn tortillas":          "Bakery",
		"sourdough bread":         "Bakery",
		"burger buns":             "Bakery",
		"ground beef":             "Meat",
		"chicken thighs":          "Meat",
		"salmon fillets":          "Seafood",
		"large shrimp":            "Seafood",
		"frozen peas and carrots": "Frozen",
		"egg noodles":             "Pantry",
		"egg yolks":               "Dairy",
		"coconut milk":            "Pantry",
		"peanut butter":           "Pantry",
		"red chili flakes":        "Spices",
		"bell pepper":             "Produce",
		"black pepper":            "Spices",
		"white miso paste":        "Condiments",
		"red wine vinegar":        "Condiments",
		"worcestershire sauce":    "Condiments",
		"kalamata olives":         "Condiments",
		"sesame oil":              "Condiments",
		"olive oil":               "Pantry",
		"silken tofu":             "Pantry",
		"day-old cooked rice":     "Pantry",
		"romaine lettuce":         "Produce",
		"feta cheese":             "Dairy",
		"dragonfruit":             "Pantry",
	}
	for name, want := range cases {
		if got := CategoryFor(name, nil); got != want {
			t.Errorf("CategoryFor(%q) = %q, want %q", name, got, want)
		}
	}
}

func TestCategoryForHouseholdOverrideWins(t *testing.T) {
	conf := ParseAisleConf("[Snacks]\ncorn tortilla chips\n[Cold]\nbutter\n")
	if got := CategoryFor("corn tortilla chips", conf); got != "Snacks" {
		t.Errorf("exact household entry = %q, want Snacks", got)
	}
	if got := CategoryFor("salted butter", conf); got != "Cold" {
		t.Errorf("household phrase inside name = %q, want Cold", got)
	}
}
