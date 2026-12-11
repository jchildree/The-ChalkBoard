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

// StepPart is one piece of a step in reading order. Kind is "text",
// "ingredient", "cookware" or "timer"; the client scales ingredient and timer
// quantities and joins the parts into the step text.
type StepPart struct {
	Kind     string  `json:"kind"`
	Text     string  `json:"text,omitempty"`
	Quantity float64 `json:"quantity,omitempty"`
	Unit     string  `json:"unit,omitempty"`
}

// ParsedRecipe is the structured, computed view of a recipe's cook_source. It is
// attached to the wire struct on read and never stored. Slices and Metadata are
// always non-nil so JSON emits [] / {} rather than null.
type ParsedRecipe struct {
	Ingredients []ParsedIngredient `json:"ingredients"`
	Cookware    []ParsedCookware   `json:"cookware"`
	Timers      []ParsedTimer      `json:"timers"`
	Steps       []string           `json:"steps"`
	StepParts   [][]StepPart       `json:"step_parts"`
	Metadata    map[string]string  `json:"metadata"`
	Servings    int                `json:"servings"`
}

func emptyParsed() ParsedRecipe {
	return ParsedRecipe{
		Ingredients: []ParsedIngredient{},
		Cookware:    []ParsedCookware{},
		Timers:      []ParsedTimer{},
		Steps:       []string{},
		StepParts:   [][]StepPart{},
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

var (
	braceAmountRe = regexp.MustCompile(`\{([^{}%]*)(%[^{}]*)?\}`)
	mixedFracRe   = regexp.MustCompile(`^(\d+)\s+(\d+)/(\d+)$`)
	rangeRe       = regexp.MustCompile(`^(.+?)\s*(?:-|\x{2013}|\bto\b)\s*(.+)$`)
)

var vulgarFracs = strings.NewReplacer(
	"\u00bd", " 1/2", "\u00bc", " 1/4", "\u00be", " 3/4", "\u2153", " 1/3", "\u2154", " 2/3",
	"\u215b", " 1/8", "\u215c", " 3/8", "\u215d", " 5/8", "\u215e", " 7/8", "\u2159", " 1/6", "\u215a", " 5/6",
)

// qtyValue reads "2", "1.5", "1/2", "1 1/2" or "1\u00bd" as a number.
func qtyValue(s string) (float64, bool) {
	s = strings.Join(strings.Fields(vulgarFracs.Replace(s)), " ")
	if s == "" {
		return 0, false
	}
	if m := mixedFracRe.FindStringSubmatch(s); m != nil {
		w, _ := strconv.Atoi(m[1])
		n, _ := strconv.Atoi(m[2])
		d, _ := strconv.Atoi(m[3])
		if d == 0 {
			return 0, false
		}
		return float64(w) + float64(n)/float64(d), true
	}
	if i := strings.Index(s, "/"); i >= 0 {
		n, err1 := strconv.Atoi(strings.TrimSpace(s[:i]))
		d, err2 := strconv.Atoi(strings.TrimSpace(s[i+1:]))
		if err1 != nil || err2 != nil || d == 0 {
			return 0, false
		}
		return float64(n) / float64(d), true
	}
	f, err := strconv.ParseFloat(s, 64)
	return f, err == nil
}

// normalizeQty rewrites an amount the cooklang parser cannot read ("1 1/2",
// "1\u00bd", "2-3") as a plain number. A range keeps its upper end so a shopping
// list buys enough. Anything else is returned unchanged.
func normalizeQty(s string) string {
	if v, ok := qtyValue(s); ok {
		return strconv.FormatFloat(v, 'f', -1, 64)
	}
	if m := rangeRe.FindStringSubmatch(strings.TrimSpace(s)); m != nil {
		if _, ok := qtyValue(m[1]); ok {
			if v, ok := qtyValue(m[2]); ok {
				return strconv.FormatFloat(v, 'f', -1, 64)
			}
		}
	}
	return s
}

// normalizeAmounts applies normalizeQty to every {amount%unit} in the source.
// Without it the parser reads a mixed fraction as 0 and the amount never scales.
func normalizeAmounts(src string) string {
	return braceAmountRe.ReplaceAllStringFunc(src, func(m string) string {
		sub := braceAmountRe.FindStringSubmatch(m)
		return "{" + normalizeQty(sub[1]) + sub[2] + "}"
	})
}

// stepParts lists a step's pieces in reading order. ok is false when the step
// has nothing to show, matching how Parse skips an empty step.
func stepParts(st cooklang.StepV2) (parts []StepPart, ok bool) {
	for _, item := range st {
		switch v := item.(type) {
		case cooklang.TextV2:
			parts = append(parts, StepPart{Kind: "text", Text: v.Value})
			if strings.TrimSpace(v.Value) != "" {
				ok = true
			}
		case cooklang.IngredientV2:
			parts = append(parts, StepPart{Kind: "ingredient", Text: v.Name, Quantity: v.Quantity, Unit: v.Units})
			ok = true
		case cooklang.CookwareV2:
			parts = append(parts, StepPart{Kind: "cookware", Text: v.Name, Quantity: v.Quantity})
			ok = true
		case cooklang.TimerV2:
			parts = append(parts, StepPart{Kind: "timer", Text: v.Name, Quantity: v.Quantity, Unit: v.Unit})
			ok = true
		}
	}
	return parts, ok
}

// Parse turns canonical Cooklang markup into a ParsedRecipe. On a parse error it
// returns a zero-valued (but non-nil-slice) ParsedRecipe plus the error; callers
// treat a parse failure as "no structure" rather than dropping the recipe.
func Parse(src string) (ParsedRecipe, error) {
	out := emptyParsed()

	src = normalizeAmounts(src)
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

	// The ordered view carries the amounts the plain step text leaves out. It is
	// used only when it lines up with Steps, so a client never pairs the wrong text.
	if v2, err := cooklang.NewParserV2(&cooklang.ParseV2Config{}).ParseString(src); err == nil {
		var parts [][]StepPart
		for _, st := range v2.Steps {
			if p, ok := stepParts(st); ok {
				parts = append(parts, p)
			}
		}
		if len(parts) == len(out.Steps) {
			out.StepParts = parts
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

// A leading amount: "1 1/2", "1\u00bd", "2", "1.5" or "1/3".
var ingredientQtyRe = regexp.MustCompile(`^\s*(\d+\s*[\x{00bc}-\x{00be}\x{2150}-\x{215e}]|\d+\s+\d+/\d+|[\d./]+|[\x{00bc}-\x{00be}\x{2150}-\x{215e}])\s*(\w+)?\s+(.*)$`)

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
