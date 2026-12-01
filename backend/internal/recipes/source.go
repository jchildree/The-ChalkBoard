package recipes

import (
	"regexp"
	"strconv"
	"strings"
)

// markupRe wants braces, so "bake @ 350" or "#2 pan" stay plain text.
var markupRe = regexp.MustCompile(`[@#~][^@#~{}\n]*\{[^}\n]*\}`)

// reconcileSource keeps cook_source and the plain ingredients/steps in step when
// a recipe is saved. old is the zero Recipe for a new one. The app shows what is
// parsed from real Cooklang, so whichever side the user changed flows into the other.
func reconcileSource(m *Recipe, old Recipe) {
	fieldsChanged := (tidy(m.Ingredients) != "" && tidy(m.Ingredients) != tidy(old.Ingredients)) ||
		(tidy(m.Steps) != "" && tidy(m.Steps) != tidy(old.Steps))
	sourceChanged := tidy(m.CookSource) != tidy(old.CookSource)

	switch {
	case markupRe.MatchString(m.Steps):
		// Cooklang pasted into the Steps box.
		pasted := tidy(m.Steps)
		p, err := Parse(pasted)
		if err != nil {
			return
		}
		if len(p.Ingredients) == 0 {
			// Only timers or cookware: keep the typed ingredients.
			m.Steps = strings.Join(p.Steps, "\n")
			m.CookSource = SynthesizeCookSource(m.Ingredients, m.Steps)
			return
		}
		m.CookSource, m.Ingredients, m.Steps = pasted, "", ""
		fillFromSource(m)
	case m.CookSource == "" || (!sourceChanged && fieldsChanged):
		// Plain text. Keep whatever half of a Cooklang recipe was not retyped.
		// ponytail: drops ">> servings" and other metadata on a plain edit.
		if m.CookSource != "" && !isPlain(old) {
			fillFromSource(m)
		}
		if m.Ingredients != "" || m.Steps != "" {
			m.CookSource = SynthesizeCookSource(m.Ingredients, m.Steps)
		}
	case sourceChanged:
		// Fields the user did not touch are stale copies of the old source.
		if !fieldsChanged {
			m.Ingredients, m.Steps = "", ""
		}
		fillFromSource(m)
	case !isPlain(*m):
		fillFromSource(m)
	}
}

// forClient attaches the parsed view. A source that was only built from the
// plain fields is withheld, so the app shows exactly what was typed.
func forClient(r *Recipe) {
	if isPlain(*r) {
		r.CookSource = ""
		return
	}
	p, _ := Parse(r.CookSource)
	r.Parsed = &p
}

func isPlain(r Recipe) bool {
	return tidy(r.CookSource) == tidy(SynthesizeCookSource(r.Ingredients, r.Steps))
}

// fillFromSource fills empty ingredients and steps from cook_source.
func fillFromSource(r *Recipe) {
	p, err := Parse(r.CookSource)
	if err != nil {
		return
	}
	if r.Steps == "" {
		r.Steps = strings.Join(p.Steps, "\n")
	}
	if r.Ingredients == "" {
		lines := make([]string, 0, len(p.Ingredients))
		for _, ing := range p.Ingredients {
			qty := ""
			if ing.Quantity > 0 {
				qty = strconv.FormatFloat(ing.Quantity, 'f', -1, 64)
			}
			lines = append(lines, strings.Join(strings.Fields(qty+" "+ing.Unit+" "+ing.Name), " "))
		}
		r.Ingredients = strings.Join(lines, "\n")
	}
}

// tidy trims every line and drops blank ones, as the app does before saving.
func tidy(s string) string {
	var out []string
	for _, line := range strings.Split(s, "\n") {
		if line = strings.TrimSpace(line); line != "" {
			out = append(out, line)
		}
	}
	return strings.Join(out, "\n")
}
