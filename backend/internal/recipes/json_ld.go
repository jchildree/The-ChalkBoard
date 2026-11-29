package recipes

import (
	"encoding/json"
	"html"
	"regexp"
	"strconv"
	"strings"
)

var scriptTagRe = regexp.MustCompile(`(?i)<script[^>]+type=["']?application/ld\+json["']?[^>]*>([\s\S]*?)</script>`)

// ExtractJSONLD parses schema.org/Recipe from JSON-LD script tags in HTML.
// Returns nil if no Recipe schema is found.
func ExtractJSONLD(page string) *ImportedRecipe {
	for _, m := range scriptTagRe.FindAllStringSubmatch(page, -1) {
		var doc any
		if err := json.Unmarshal([]byte(strings.TrimSpace(m[1])), &doc); err != nil {
			continue
		}
		if r := findRecipe(doc); r != nil {
			return r
		}
	}
	return nil
}

// findRecipe looks through arrays and "@graph" wrappers for a Recipe object.
func findRecipe(node any) *ImportedRecipe {
	switch n := node.(type) {
	case []any:
		for _, v := range n {
			if r := findRecipe(v); r != nil {
				return r
			}
		}
	case map[string]any:
		if isType(n["@type"], "Recipe") {
			return extractFromObject(n)
		}
		return findRecipe(n["@graph"])
	}
	return nil
}

// isType matches "@type", which may be a string or an array of strings.
func isType(t any, want string) bool {
	for _, s := range stringList(t) {
		if strings.EqualFold(s, want) {
			return true
		}
	}
	return false
}

func stringList(v any) []string {
	switch x := v.(type) {
	case string:
		return []string{x}
	case []any:
		var out []string
		for _, item := range x {
			if s, ok := item.(string); ok {
				out = append(out, s)
			}
		}
		return out
	}
	return nil
}

// cleanText turns a JSON-LD string into one line of plain text.
func cleanText(s string) string {
	s = stripTags(html.UnescapeString(s))
	return strings.Join(strings.Fields(s), " ")
}

func extractFromObject(obj map[string]any) *ImportedRecipe {
	name, _ := obj["name"].(string)
	title := cleanText(name)
	if title == "" {
		return nil
	}

	ingredients := []string{}
	for _, s := range stringList(obj["recipeIngredient"]) {
		if line := cleanText(s); line != "" {
			ingredients = append(ingredients, line)
		}
	}
	steps := instructionSteps(obj["recipeInstructions"])

	servings := ""
	if yields := stringList(obj["recipeYield"]); len(yields) > 0 {
		servings = cleanText(yields[0])
	}

	minutes := isoMinutes(obj["totalTime"])
	if minutes == 0 {
		minutes = isoMinutes(obj["prepTime"]) + isoMinutes(obj["cookTime"])
	}

	description, _ := obj["description"].(string)
	cuisine := ""
	if c := stringList(obj["recipeCuisine"]); len(c) > 0 {
		cuisine = cleanText(c[0])
	}

	return &ImportedRecipe{
		CookSource:  buildCookSource(servings, ingredients, steps),
		Title:       title,
		Ingredients: ingredients,
		Steps:       steps,
		Description: cleanText(description),
		Minutes:     minutes,
		Cuisine:     cuisine,
		ImageURL:    imageURL(obj["image"]),
	}
}

// instructionSteps flattens strings, HowToStep and HowToSection entries.
func instructionSteps(v any) []string {
	steps := []string{}
	switch x := v.(type) {
	case string:
		for _, line := range strings.Split(x, "\n") {
			if s := cleanText(line); s != "" {
				steps = append(steps, s)
			}
		}
	case []any:
		for _, item := range x {
			steps = append(steps, instructionSteps(item)...)
		}
	case map[string]any:
		if nested, ok := x["itemListElement"]; ok {
			return instructionSteps(nested)
		}
		text, _ := x["text"].(string)
		if s := cleanText(text); s != "" {
			steps = append(steps, s)
		}
	}
	return steps
}

// imageURL accepts a URL, an ImageObject, or a list of either.
func imageURL(v any) string {
	switch x := v.(type) {
	case string:
		if strings.HasPrefix(x, "https://") || strings.HasPrefix(x, "http://") {
			return x
		}
	case []any:
		for _, item := range x {
			if u := imageURL(item); u != "" {
				return u
			}
		}
	case map[string]any:
		return imageURL(x["url"])
	}
	return ""
}

var isoDurationRe = regexp.MustCompile(`^P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:\d+S)?)?$`)

// isoMinutes reads an ISO 8601 duration such as "PT1H15M"; 0 if unreadable.
func isoMinutes(v any) int {
	s, _ := v.(string)
	m := isoDurationRe.FindStringSubmatch(strings.ToUpper(strings.TrimSpace(s)))
	if m == nil {
		return 0
	}
	days, _ := strconv.Atoi(m[1])
	hours, _ := strconv.Atoi(m[2])
	mins, _ := strconv.Atoi(m[3])
	return days*24*60 + hours*60 + mins
}

// Characters that would be read as Cooklang markup inside an ingredient line.
var cooklangMarkup = strings.NewReplacer("@", "", "#", "", "~", "", "{", "(", "}", ")")

// buildCookSource puts the ingredients in one "Gather" step, so the parsed
// recipe has no step made of bare ingredient lines.
func buildCookSource(servings string, ingredients, steps []string) string {
	var b strings.Builder
	if servings != "" {
		b.WriteString(">> servings: ")
		b.WriteString(servings)
		b.WriteString("\n\n")
	}
	if len(ingredients) > 0 {
		marked := make([]string, len(ingredients))
		for i, ing := range ingredients {
			marked[i] = "@" + cooklangMarkup.Replace(ing) + "{}"
		}
		b.WriteString("Gather " + strings.Join(marked, ", ") + ".\n\n")
	}
	for _, step := range steps {
		b.WriteString(step)
		b.WriteString("\n\n")
	}
	return strings.TrimRight(b.String(), "\n") + "\n"
}
