package recipes

import (
	"context"
	"reflect"
	"strings"
	"testing"
)

func TestExtractJSONLDFromGraphWithSections(t *testing.T) {
	page := `<script type="application/ld+json">{"@graph":[{"@type":"WebPage"},{"@type":["Recipe"],
		"name":"Soup &amp; Bread","totalTime":"PT1H15M","image":[{"url":"https://example.com/a.jpg"}],
		"recipeIngredient":["1 cup onion, chopped"],
		"recipeInstructions":[{"@type":"HowToSection","itemListElement":[{"@type":"HowToStep","text":"<p>Cook\n it.</p>"}]}]}]}</script>`

	r := ExtractJSONLD(page)
	if r == nil {
		t.Fatal("no recipe found")
	}
	if r.Title != "Soup & Bread" || r.Minutes != 75 || r.ImageURL != "https://example.com/a.jpg" {
		t.Fatalf("got %+v", r)
	}
	if !reflect.DeepEqual(r.Steps, []string{"Cook it."}) {
		t.Fatalf("steps = %q", r.Steps)
	}
	parsed, err := Parse(r.CookSource)
	if err != nil || len(parsed.Steps) != 2 || !strings.HasPrefix(parsed.Steps[0], "Gather ") {
		t.Fatalf("parsed steps = %q, err = %v", parsed.Steps, err)
	}
}

func TestImportRefusesPrivateAddresses(t *testing.T) {
	for _, u := range []string{"http://127.0.0.1:8080/", "http://10.0.0.1/", "http://169.254.169.254/"} {
		_, err := ImportFromURL(context.Background(), u, nil)
		if err == nil || !strings.Contains(err.Error(), "not public") {
			t.Errorf("%s: err = %v", u, err)
		}
	}
}

func TestIngredientTokensSkipAmountsAndUnits(t *testing.T) {
	got := ingredientTokens([]string{"2 cups (250g) flour", "1/2 teaspoon salt", "1 large egg", "bread"})
	want := map[string]bool{"flour": true, "salt": true, "egg": true, "bread": true}
	if !reflect.DeepEqual(got, want) {
		t.Fatalf("tokens = %v", got)
	}
}
