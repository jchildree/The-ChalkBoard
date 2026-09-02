package recipes

import (
	"encoding/json"
	"regexp"
	"strings"
)

var scriptTagRe = regexp.MustCompile(`(?i)<script[^>]+type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>`)

// ExtractJSONLD parses schema.org/Recipe from JSON-LD script tags in HTML.
// Returns nil if no Recipe schema is found.
func ExtractJSONLD(html string) *ImportedRecipe {
	matches := scriptTagRe.FindAllStringSubmatch(html, -1)
	for _, m := range matches {
		raw := strings.TrimSpace(m[1])
		r := tryParseRecipeJSON([]byte(raw))
		if r != nil {
			return r
		}
	}
	return nil
}

func tryParseRecipeJSON(data []byte) *ImportedRecipe {
	// schema.org documents may be a single object or an array.
	var single map[string]any
	if err := json.Unmarshal(data, &single); err == nil {
		return extractFromObject(single)
	}
	var arr []map[string]any
	if err := json.Unmarshal(data, &arr); err == nil {
		for _, obj := range arr {
			if r := extractFromObject(obj); r != nil {
				return r
			}
		}
	}
	return nil
}

func extractFromObject(obj map[string]any) *ImportedRecipe {
	t, _ := obj["@type"].(string)
	if !strings.EqualFold(t, "Recipe") {
		// @type may be an array
		types, ok := obj["@type"].([]any)
		if !ok {
			return nil
		}
		found := false
		for _, v := range types {
			if s, _ := v.(string); strings.EqualFold(s, "Recipe") {
				found = true
				break
			}
		}
		if !found {
			return nil
		}
	}

	title, _ := obj["name"].(string)
	if title == "" {
		return nil
	}

	var ingredientLines []string
	if raw, ok := obj["recipeIngredient"].([]any); ok {
		for _, v := range raw {
			if s, _ := v.(string); s != "" {
				ingredientLines = append(ingredientLines, s)
			}
		}
	}

	var steps []string
	switch iv := obj["recipeInstructions"].(type) {
	case []any:
		for _, v := range iv {
			switch step := v.(type) {
			case string:
				if step != "" {
					steps = append(steps, step)
				}
			case map[string]any:
				if text, _ := step["text"].(string); text != "" {
					steps = append(steps, text)
				}
			}
		}
	case string:
		if iv != "" {
			steps = append(steps, iv)
		}
	}

	servings := ""
	switch sv := obj["recipeYield"].(type) {
	case string:
		servings = sv
	case []any:
		if len(sv) > 0 {
			switch first := sv[0].(type) {
			case string:
				servings = first
			}
		}
	}

	cookSrc := buildCookSource(servings, ingredientLines, steps)
	return &ImportedRecipe{
		CookSource:  cookSrc,
		Title:       title,
		Ingredients: ingredientLines,
	}
}

func buildCookSource(servings string, ingredients, steps []string) string {
	var b strings.Builder
	if servings != "" {
		b.WriteString(">> servings: ")
		b.WriteString(servings)
		b.WriteString("\n\n")
	}
	for _, ing := range ingredients {
		b.WriteString("@")
		b.WriteString(ing)
		b.WriteString("{}\n")
	}
	if len(ingredients) > 0 && len(steps) > 0 {
		b.WriteString("\n")
	}
	for _, step := range steps {
		b.WriteString(step)
		b.WriteString("\n\n")
	}
	return strings.TrimRight(b.String(), "\n") + "\n"
}
