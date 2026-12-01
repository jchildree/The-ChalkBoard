package recipes

import "testing"

func TestReconcileSource(t *testing.T) {
	const src = ">> servings: 2\n\nMix @flour{3%cups} and @green onions{3}.\n\nAdd @salt{}."
	const ing = "3 cups flour\n3 green onions\nsalt"
	const steps = "Mix flour and green onions.\nAdd salt."

	save := func(m, old Recipe) Recipe {
		reconcileSource(&m, old)
		return m
	}
	// check also asserts what the app is sent: parsed Cooklang, or the plain fields only.
	check := func(name string, got Recipe, wantIng, wantSteps string, cooklang bool) {
		t.Helper()
		if got.Ingredients != wantIng || got.Steps != wantSteps {
			t.Fatalf("%s: ingredients %q steps %q", name, got.Ingredients, got.Steps)
		}
		forClient(&got)
		if (got.Parsed != nil) != cooklang || (got.CookSource != "") != cooklang {
			t.Fatalf("%s: cooklang=%v source %q", name, !cooklang, got.CookSource)
		}
	}

	typed := save(Recipe{CookSource: src}, Recipe{})
	check("cooklang box only", typed, ing, steps, true)

	pasted := save(Recipe{Steps: "Mix @flour{3%cups} and @green onions{3}.\nAdd @salt{}."}, Recipe{})
	check("pasted into steps", pasted, ing, steps, true)
	if p, _ := Parse(pasted.CookSource); len(p.Ingredients) != 3 || len(p.Steps) != 2 {
		t.Fatalf("pasted source = %q", pasted.CookSource)
	}

	timerOnly := save(Recipe{Ingredients: "bread", Steps: "Toast for ~{2%minutes}."}, Recipe{})
	check("timer markup only", timerOnly, "bread", "Toast for 2 minutes.", false)

	plain := save(Recipe{Ingredients: "bread", Steps: "Toast it @ 350 in the #2 slot."}, Recipe{})
	check("plain text", plain, "bread", "Toast it @ 350 in the #2 slot.", false)

	again := plain
	again.CookSource, again.Steps = "", "Toast it twice."
	check("plain edit of plain", save(again, plain), "bread", "Toast it twice.", false)

	edited := typed
	edited.Steps = "Do it my way."
	check("plain edit of cooklang", save(edited, typed), ing, "Do it my way.", false)

	newSource := typed
	newSource.CookSource = "Boil @water{1%l}."
	check("source edit", save(newSource, typed), "1 l water", "Boil water.", true)

	renamed := typed
	renamed.Title = "Renamed"
	if got := save(renamed, typed); got.CookSource != src {
		t.Fatalf("unrelated save rewrote source: %q", got.CookSource)
	}
}
