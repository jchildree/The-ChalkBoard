package recipes

import (
	"regexp"
	"strings"
)

// DedupCandidate is a recipe that may duplicate an import candidate.
type DedupCandidate struct {
	ID                string  `json:"id"`
	Title             string  `json:"title"`
	TitleSimilarity   float64 `json:"titleSimilarity"`
	IngredientOverlap float64 `json:"ingredientOverlap"`
}

var nonAlnum = regexp.MustCompile(`[^a-z0-9 ]+`)

var stopWords = map[string]bool{
	"soup": true, "sauce": true, "baked": true, "roasted": true,
	"grilled": true, "with": true, "and": true, "of": true,
	"the": true, "a": true, "in": true,
}

func normalizeTitle(s string) string {
	s = strings.ToLower(s)
	s = nonAlnum.ReplaceAllString(s, "")
	parts := strings.Fields(s)
	kept := parts[:0]
	for _, p := range parts {
		if !stopWords[p] {
			kept = append(kept, p)
		}
	}
	return strings.Join(kept, " ")
}

func levenshtein(a, b string) int {
	la, lb := len(a), len(b)
	prev := make([]int, lb+1)
	curr := make([]int, lb+1)
	for j := 0; j <= lb; j++ {
		prev[j] = j
	}
	for i := 1; i <= la; i++ {
		curr[0] = i
		for j := 1; j <= lb; j++ {
			if a[i-1] == b[j-1] {
				curr[j] = prev[j-1]
			} else {
				curr[j] = 1 + min3(prev[j], curr[j-1], prev[j-1])
			}
		}
		prev, curr = curr, prev
	}
	return prev[lb]
}

func min3(a, b, c int) int {
	if a < b {
		if a < c {
			return a
		}
		return c
	}
	if b < c {
		return b
	}
	return c
}

func maxInt(a, b int) int {
	if a > b {
		return a
	}
	return b
}

func titleSimilarity(normA, normB string) float64 {
	if normA == normB {
		return 1.0
	}
	if strings.Contains(normA, normB) || strings.Contains(normB, normA) {
		return 1.0
	}
	maxLen := maxInt(len(normA), len(normB))
	if maxLen == 0 {
		return 1.0
	}
	return 1.0 - float64(levenshtein(normA, normB))/float64(maxLen)
}

var nonAlnumFirst = regexp.MustCompile(`[^a-z0-9]+`)

var measureWords = map[string]bool{
	"cup": true, "cups": true, "tbsp": true, "tablespoon": true, "tablespoons": true,
	"tsp": true, "teaspoon": true, "teaspoons": true, "g": true, "kg": true, "ml": true,
	"l": true, "oz": true, "ounce": true, "ounces": true, "lb": true, "lbs": true,
	"pound": true, "pounds": true, "pinch": true, "can": true, "cans": true,
	"clove": true, "cloves": true, "large": true, "medium": true, "small": true,
	"and": true, "of": true, "a": true,
}

func ingredientTokens(ingredients []string) map[string]bool {
	tokens := make(map[string]bool, len(ingredients))
	for _, ing := range ingredients {
		ing = strings.ToLower(ing)
		// The first word that is not an amount or a unit.
		for _, word := range strings.Fields(ing) {
			tok := nonAlnumFirst.ReplaceAllString(word, "")
			if tok == "" || strings.ContainsAny(tok, "0123456789") || measureWords[tok] {
				continue
			}
			tokens[tok] = true
			break
		}
	}
	return tokens
}

func jaccard(a, b map[string]bool) float64 {
	if len(a) == 0 && len(b) == 0 {
		return 0
	}
	inter := 0
	for k := range a {
		if b[k] {
			inter++
		}
	}
	union := len(a) + len(b) - inter
	if union == 0 {
		return 0
	}
	return float64(inter) / float64(union)
}

// FindDuplicates returns existing recipes whose title similarity >= 0.6 or
// ingredient overlap >= 0.4 against the candidate.
func FindDuplicates(title string, ingredients []string, existing []Recipe) []DedupCandidate {
	normTitle := normalizeTitle(title)
	inTokens := ingredientTokens(ingredients)

	var out []DedupCandidate
	for _, r := range existing {
		if r.Deleted {
			continue
		}
		ts := titleSimilarity(normTitle, normalizeTitle(r.Title))

		parsed, _ := Parse(r.CookSource)
		exNames := make([]string, len(parsed.Ingredients))
		for i, ing := range parsed.Ingredients {
			exNames[i] = ing.Name
		}
		overlap := jaccard(inTokens, ingredientTokens(exNames))

		if ts >= 0.6 || overlap >= 0.4 {
			out = append(out, DedupCandidate{
				ID:                r.ID,
				Title:             r.Title,
				TitleSimilarity:   ts,
				IngredientOverlap: overlap,
			})
		}
	}
	return out
}

// strictTitleSimilarity is edit-distance similarity on normalized titles with
// no substring shortcut, so "Dal" never matches "Garlic Chana Dal".
func strictTitleSimilarity(a, b string) float64 {
	if a == b {
		return 1.0
	}
	maxLen := maxInt(len(a), len(b))
	if maxLen == 0 {
		return 0
	}
	return 1.0 - float64(levenshtein(a, b))/float64(maxLen)
}

// FindStrictDuplicate returns the first existing recipe that is clearly the
// same dish: near-identical title, or a similar title with mostly the same
// ingredients. FindDuplicates only suggests candidates; this decides when an
// add is blocked.
func FindStrictDuplicate(title string, ingredients []string, existing []Recipe) (DedupCandidate, bool) {
	normTitle := normalizeTitle(title)
	inTokens := ingredientTokens(ingredients)
	for _, r := range existing {
		if r.Deleted {
			continue
		}
		ts := strictTitleSimilarity(normTitle, normalizeTitle(r.Title))
		if ts < 0.7 {
			continue
		}
		parsed, _ := Parse(r.CookSource)
		names := make([]string, len(parsed.Ingredients))
		for i, ing := range parsed.Ingredients {
			names[i] = ing.Name
		}
		overlap := jaccard(inTokens, ingredientTokens(names))
		if ts >= 0.9 || overlap >= 0.6 {
			return DedupCandidate{ID: r.ID, Title: r.Title, TitleSimilarity: ts, IngredientOverlap: overlap}, true
		}
	}
	return DedupCandidate{}, false
}
