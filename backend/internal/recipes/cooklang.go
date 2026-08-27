package recipes

import (
	"fmt"
	"regexp"
	"strconv"
	"strings"

	cooklang "github.com/aquilax/cooklang-go"
)

// ParsedIngredient is one ingredient extracted from Cooklang markup. Quantity is
// 0 when the source leaves it unspecified.
type ParsedIngredient struct {
	Name     string  `json:"name"`
	Quantity float64 `json:"quantity"`
	Unit     string  `json:"unit"`
}

// ParsedCookware is one cookware item extracted from Cooklang markup.
type ParsedCookware struct {
	Name     string  `json:"name"`
	Quantity float64 `json:"quantity"`
}

// ParsedTimer is one timer. Seconds is normalized from the source unit; Raw is
// the human-readable "duration unit" as written.
type ParsedTimer struct {
	Name    string  `json:"name"`
	Seconds float64 `json:"seconds"`
	Raw     string  `json:"raw"`
}

// ParsedRecipe is the structured, computed view of a recipe's cook_source. It is
// attached to the wire struct on read and never stored. Slices and Metadata are
// always non-nil so JSON emits [] / {} rather than null.
type ParsedRecipe struct {
	Ingredients []ParsedIngredient `json:"ingredients"`
	Cookware    []ParsedCookware   `json:"cookware"`
	Timers      []ParsedTimer      `json:"timers"`
	Steps       []string           `json:"steps"`
	Metadata    map[string]string  `json:"metadata"`
	Servings    int                `json:"servings"`
}

func emptyParsed() ParsedRecipe {
	return ParsedRecipe{
		Ingredients: []ParsedIngredient{},
		Cookware:    []ParsedCookware{},
		Timers:      []ParsedTimer{},
		Steps:       []string{},
		Metadata:    map[string]string{},
	}
}

// timerSeconds normalizes a Cooklang timer duration to seconds. Unrecognized
// units are treated as seconds.
func timerSeconds(duration float64, unit string) float64 {
	switch strings.ToLower(strings.TrimSpace(unit)) {
	case "hour", "hours", "hr", "hrs", "h":
		return duration * 3600
	case "minute", "minutes", "min", "mins", "m":
		return duration * 60
	default:
		return duration
	}
}

func timerRaw(duration float64, unit string) string {
	num := strconv.FormatFloat(duration, 'f', -1, 64)
	if unit == "" {
		return num
	}
	return num + " " + unit
}

// Parse turns canonical Cooklang markup into a ParsedRecipe. On a parse error it
// returns a zero-valued (but non-nil-slice) ParsedRecipe plus the error; callers
// treat a parse failure as "no structure" rather than dropping the recipe.
func Parse(src string) (ParsedRecipe, error) {
	out := emptyParsed()

	recipe, err := cooklang.ParseString(src)
	if err != nil {
		return out, err
	}

	for _, step := range recipe.Steps {
		for _, ing := range step.Ingredients {
			out.Ingredients = append(out.Ingredients, ParsedIngredient{
				Name:     ing.Name,
				Quantity: ing.Amount.Quantity,
				Unit:     ing.Amount.Unit,
			})
		}
		for _, cw := range step.Cookware {
			out.Cookware = append(out.Cookware, ParsedCookware{
				Name:     cw.Name,
				Quantity: cw.Quantity,
			})
		}
		for _, tm := range step.Timers {
			out.Timers = append(out.Timers, ParsedTimer{
				Name:    tm.Name,
				Seconds: timerSeconds(tm.Duration, tm.Unit),
				Raw:     timerRaw(tm.Duration, tm.Unit),
			})
		}
		if d := strings.TrimSpace(step.Directions); d != "" {
			out.Steps = append(out.Steps, d)
		}
	}

	// cooklang Metadata is map[string]any; flatten to strings for the wire.
	for k, v := range recipe.Metadata {
		out.Metadata[k] = fmt.Sprintf("%v", v)
	}

	if raw, ok := out.Metadata["servings"]; ok {
		out.Servings = leadingInt(raw)
	}

	return out, nil
}

// leadingInt parses the leading integer of a string (e.g. "4 people" -> 4),
// returning 0 when no integer prefix is present.
func leadingInt(s string) int {
	s = strings.TrimSpace(s)
	i := 0
	for i < len(s) && s[i] >= '0' && s[i] <= '9' {
		i++
	}
	if i == 0 {
		return 0
	}
	n, err := strconv.Atoi(s[:i])
	if err != nil {
		return 0
	}
	return n
}

var ingredientQtyRe = regexp.MustCompile(`^\s*([\d./]+)\s*(\w+)?\s+(.*)$`)

// SynthesizeCookSource builds best-effort canonical Cooklang markup from the
// legacy newline-joined ingredients and steps text. Ingredient lines with a
// leading "qty unit rest" pattern become @name{qty%unit}; other ingredient lines
// become @line{}. Each step line is emitted verbatim as its own paragraph.
//
// ponytail: heuristic backfill, not a real NLP ingredient parser.
// Recipes needing precise structure get re-entered as Cooklang by hand.
func SynthesizeCookSource(ingredients, steps string) string {
	var b strings.Builder

	for _, line := range strings.Split(ingredients, "\n") {
		line = strings.TrimSpace(line)
		if line == "" {
			continue
		}
		if m := ingredientQtyRe.FindStringSubmatch(line); m != nil {
			qty := m[1]
			unit := m[2]
			name := strings.TrimSpace(m[3])
			if name == "" {
				b.WriteString("@" + line + "{}\n")
				continue
			}
			if unit != "" {
				b.WriteString("@" + name + "{" + qty + "%" + unit + "}\n")
			} else {
				b.WriteString("@" + name + "{" + qty + "}\n")
			}
			continue
		}
		b.WriteString("@" + line + "{}\n")
	}

	for _, line := range strings.Split(steps, "\n") {
		line = strings.TrimSpace(line)
		if line == "" {
			continue
		}
		b.WriteString("\n" + line + "\n")
	}

	return b.String()
}
