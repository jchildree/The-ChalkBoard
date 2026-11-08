package shopping

import (
	"sort"
	"strings"

	"github.com/chalkboard/api/internal/recipes"
)

type Source struct {
	CookSource string
	Scale      float64
}

type LineItem struct {
	Name     string  `json:"name"`
	Quantity float64 `json:"quantity"`
	Unit     string  `json:"unit"`
}

type Aisle struct {
	Name  string     `json:"name"`
	Items []LineItem `json:"items"`
}

type Result struct {
	Aisles    []Aisle    `json:"aisles"`
	Ungrouped []LineItem `json:"ungrouped"`
}

type itemKey struct {
	name string
	unit string
}

func norm(scale float64) float64 {
	if scale <= 0 {
		return 1
	}
	return scale
}

// Aggregate parses each source, scales ingredient quantities by
// source.Scale*globalScale, sums by (lowercased name, unit), then buckets by
// aisle. Every item gets an aisle (see CategoryFor), so Ungrouped is always empty;
// the field stays for API compatibility. Output ordering is deterministic
// (aisles by name, items by name).
func Aggregate(sources []Source, globalScale float64, aisles map[string]string) Result {
	type agg struct {
		display  string
		unit     string
		quantity float64
	}
	sums := make(map[itemKey]*agg)

	for _, src := range sources {
		factor := norm(src.Scale) * norm(globalScale)
		parsed, err := recipes.Parse(src.CookSource)
		if err != nil {
			continue
		}
		for _, ing := range parsed.Ingredients {
			key := itemKey{name: strings.Join(tokenize(ing.Name), " "), unit: strings.ToLower(strings.TrimSpace(ing.Unit))}
			a, ok := sums[key]
			if !ok {
				a = &agg{display: strings.TrimSpace(ing.Name), unit: ing.Unit}
				sums[key] = a
			}
			if ing.Quantity <= 0 {
				// No amount listed counts as one per recipe, unscaled; the user can edit it on the list.
				a.quantity++
				continue
			}
			a.quantity += ing.Quantity * factor
		}
	}

	byAisle := make(map[string][]LineItem)
	var ungrouped []LineItem
	for _, a := range sums {
		item := LineItem{Name: a.display, Quantity: a.quantity, Unit: a.unit}
		cat := CategoryFor(a.display, aisles)
		byAisle[cat] = append(byAisle[cat], item)
	}

	names := make([]string, 0, len(byAisle))
	for name := range byAisle {
		names = append(names, name)
	}
	sort.Strings(names)

	result := Result{Aisles: []Aisle{}, Ungrouped: []LineItem{}}
	for _, name := range names {
		items := byAisle[name]
		sortItems(items)
		result.Aisles = append(result.Aisles, Aisle{Name: name, Items: items})
	}
	sortItems(ungrouped)
	result.Ungrouped = append(result.Ungrouped, ungrouped...)
	return result
}

func sortItems(items []LineItem) {
	sort.Slice(items, func(i, j int) bool {
		if items[i].Name != items[j].Name {
			return items[i].Name < items[j].Name
		}
		return items[i].Unit < items[j].Unit
	})
}
