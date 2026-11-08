package shopping

import (
	"strings"
	"unicode"
)

const fallbackAisle = "Pantry"

// builtinAisles maps ingredient words and phrases to a store aisle. Matching is
// on whole words and the longest phrase wins, so "peanut butter" (Pantry) beats
// "butter" (Dairy) and "crushed tomato" (Pantry) beats "tomato" (Produce).
var builtinAisles = buildBuiltin(map[string][]string{
	"Produce": {
		"onion", "red onion", "green onion", "scallion", "shallot", "garlic", "garlic clove", "ginger",
		"tomato", "cherry tomato", "potato", "sweet potato", "carrot", "celery", "lettuce", "romaine",
		"spinach", "kale", "arugula", "cabbage", "broccoli", "cauliflower", "zucchini", "cucumber",
		"bell pepper", "jalapeno", "chili pepper", "mushroom", "corn", "avocado", "lemon", "lime",
		"apple", "banana", "orange", "berries", "berry", "grape", "mango", "pineapple", "peach",
		"basil", "cilantro", "parsley", "chives", "mint", "dill", "rosemary", "thyme", "sage",
		"fresh herbs", "eggplant", "squash", "pumpkin", "peas", "green beans", "asparagus", "radish",
	},
	"Dairy": {
		"milk", "butter", "ghee", "cheese", "cheddar", "mozzarella", "parmesan", "pecorino",
		"feta", "ricotta", "cream", "sour cream", "heavy cream", "half and half", "yogurt",
		"egg", "egg yolk", "egg white", "cream cheese", "buttermilk",
	},
	"Meat": {
		"chicken", "beef", "ground beef", "steak", "pork", "bacon", "guanciale", "pancetta",
		"sausage", "ham", "turkey", "lamb", "ground turkey", "ground pork", "prosciutto",
	},
	"Seafood": {
		"salmon", "shrimp", "tuna", "cod", "tilapia", "fish", "crab", "scallop", "anchovy", "anchovies",
	},
	"Bakery": {
		"bread", "sourdough", "bagel", "tortilla", "baguette", "bun", "burger bun", "roll", "pita",
		"naan", "croutons", "breadcrumbs", "english muffin", "wrap",
	},
	"Frozen": {
		"frozen", "frozen pea", "frozen berry", "ice cream", "ice",
	},
	"Spices": {
		"salt", "flaky salt", "black pepper", "pepper", "cumin", "cumin seed", "paprika", "turmeric",
		"cayenne", "chili powder", "chili flakes", "red chili flake", "garlic powder", "onion powder",
		"oregano", "dried oregano", "dried thyme", "dried dill", "dried herbs", "garam masala",
		"curry powder", "cinnamon", "nutmeg", "coriander", "sesame seed", "bay leaf", "vanilla",
		"baking powder", "baking soda", "italian seasoning", "seasoning", "spice",
	},
	"Condiments": {
		"mayonnaise", "mustard", "dijon", "ketchup", "soy sauce", "worcestershire", "hot sauce",
		"salsa", "balsamic", "balsamic glaze", "red wine vinegar", "vinegar", "mirin", "honey",
		"maple syrup", "syrup", "miso", "white miso paste", "sesame oil", "fish sauce", "tahini",
		"jam", "dressing", "olive", "kalamata", "pickle", "capers",
	},
	"Pantry": {
		"flour", "sugar", "brown sugar", "rice", "arborio", "pasta", "spaghetti", "linguine",
		"noodle", "egg noodle", "oat", "rolled oat", "olive oil", "oil", "neutral oil", "vegetable oil",
		"coconut milk", "broth", "stock", "vegetable broth", "dashi", "wakame", "lentil", "red lentil",
		"chickpea", "black bean", "bean", "crushed tomato", "diced tomato", "canned tomato",
		"tomato sauce", "tomato paste", "peanut butter", "tofu", "silken tofu", "water", "wine",
		"white wine", "coconut", "nut", "almond", "walnut", "pecan", "seeds", "cornstarch",
	},
})

type phrase struct {
	words    []string
	category string
}

func buildBuiltin(src map[string][]string) []phrase {
	var out []phrase
	for category, list := range src {
		for _, p := range list {
			out = append(out, phrase{words: tokenize(p), category: category})
		}
	}
	return out
}

func tokenize(s string) []string {
	f := strings.FieldsFunc(strings.ToLower(s), func(r rune) bool {
		return !unicode.IsLetter(r)
	})
	for i, w := range f {
		f[i] = singular(w)
	}
	return f
}

func singular(w string) string {
	switch {
	case len(w) > 4 && strings.HasSuffix(w, "ies"):
		return w[:len(w)-3] + "y"
	case len(w) > 4 && strings.HasSuffix(w, "oes"):
		return w[:len(w)-2]
	case len(w) > 3 && strings.HasSuffix(w, "ses"):
		return w[:len(w)-2]
	case len(w) > 3 && strings.HasSuffix(w, "s") && !strings.HasSuffix(w, "ss"):
		return w[:len(w)-1]
	}
	return w
}

// matchLongest returns the category of the longest phrase found as a run of
// whole words inside name, and the phrase length (0 when nothing matched). Ties
// go to the phrase that ends last: the final word is the head noun, so
// "corn tortilla" is a tortilla, not corn.
func matchLongest(name []string, phrases []phrase) (string, int) {
	best, bestLen, bestEnd := "", 0, -1
	for _, p := range phrases {
		n := len(p.words)
		if n == 0 || n < bestLen || n > len(name) {
			continue
		}
		for i := 0; i+n <= len(name); i++ {
			if !equalWords(name[i:i+n], p.words) {
				continue
			}
			if n > bestLen || i+n > bestEnd {
				best, bestLen, bestEnd = p.category, n, i+n
			}
			break
		}
	}
	return best, bestLen
}

func equalWords(a, b []string) bool {
	for i := range a {
		if a[i] != b[i] {
			return false
		}
	}
	return true
}

// confPhrases turns a household aisle map into phrases so its entries also match
// inside longer names ("fresh basil" matches a stored "basil").
func confPhrases(aisles map[string]string) []phrase {
	out := make([]phrase, 0, len(aisles))
	for k, v := range aisles {
		out = append(out, phrase{words: tokenize(k), category: v})
	}
	return out
}
