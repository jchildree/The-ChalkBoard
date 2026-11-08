package shopping

import (
	"strings"
	"unicode"
)

const fallbackAisle = "Pantry"

// builtinAisles maps ingredient words and phrases to a store aisle. Matching is
// on whole words and the longest phrase wins, so "peanut butter" (Pantry) beats
// "butter" (Dairy). Equal lengths go to the later phrase: the last word is the
// head noun, so "corn tortilla" is a tortilla, not corn.
var builtinAisles = buildBuiltin(map[string][]string{
	"Produce": {
		"onion", "red onion", "green onion", "scallion", "shallot", "leek", "garlic", "garlic clove", "ginger",
		"tomato", "cherry tomato", "tomatillo", "potato", "sweet potato", "yam", "carrot", "celery", "lettuce",
		"romaine", "spinach", "kale", "arugula", "chard", "collard", "watercress", "cabbage", "bok choy",
		"broccoli", "broccolini", "cauliflower", "zucchini", "cucumber", "bell pepper", "jalapeno", "serrano",
		"poblano", "habanero", "chili", "chili pepper", "green chili", "mushroom", "corn", "avocado", "lemon",
		"lime", "lemon juice", "lime juice", "apple", "banana", "orange", "grapefruit", "berry", "strawberry",
		"blueberry", "raspberry", "blackberry", "cherry", "grape", "mango", "pineapple", "peach", "pear",
		"plum", "kiwi", "melon", "watermelon", "cantaloupe", "pomegranate", "fig", "basil", "cilantro",
		"parsley", "chives", "mint", "dill", "rosemary", "thyme", "sage", "tarragon", "fresh oregano",
		"fresh herbs", "eggplant", "squash", "pumpkin", "pea", "snap pea", "snow pea", "green bean",
		"asparagus", "radish", "beet", "turnip", "parsnip", "artichoke", "brussels sprout", "fennel", "okra",
		"bean sprout", "sprout", "mixed green", "salad mix", "salad green", "microgreen", "edamame",
	},
	"Dairy": {
		"milk", "butter", "ghee", "margarine", "cheese", "cheddar", "mozzarella", "parmesan", "pecorino",
		"feta", "ricotta", "mascarpone", "gouda", "swiss", "provolone", "brie", "goat cheese",
		"cottage cheese", "cream cheese", "cream", "sour cream", "heavy cream", "whipping cream",
		"half and half", "creme fraiche", "yogurt", "kefir", "buttermilk", "egg", "egg yolk", "egg white",
	},
	"Meat": {
		"chicken", "beef", "ground beef", "steak", "pork", "bacon", "guanciale", "pancetta", "sausage",
		"ham", "turkey", "lamb", "veal", "duck", "ground turkey", "ground pork", "prosciutto", "salami",
		"pepperoni", "chorizo", "bratwurst", "hot dog", "meatball", "rib", "brisket", "roast",
		"tenderloin", "sirloin", "chuck", "drumstick", "wing",
	},
	"Seafood": {
		"salmon", "shrimp", "prawn", "tuna", "cod", "tilapia", "halibut", "trout", "snapper", "bass",
		"catfish", "mahi", "sardine", "anchovy", "fish", "crab", "lobster", "scallop", "mussel", "clam",
		"oyster", "squid", "calamari",
	},
	"Bakery": {
		"bread", "sourdough", "bagel", "tortilla", "baguette", "bun", "burger bun", "roll", "pita", "naan",
		"croutons", "breadcrumb", "english muffin", "muffin", "croissant", "brioche", "ciabatta", "wrap",
		"pizza dough", "dough", "pie crust", "cake",
	},
	"Frozen": {
		"ice cream", "ice", "ice cube", "popsicle", "sorbet",
	},
	"Spices": {
		"salt", "flaky salt", "black pepper", "pepper", "peppercorn", "pepper flake", "red pepper flake",
		"cumin", "cumin seed", "paprika", "turmeric", "cayenne", "chili powder", "chili flake",
		"red chili flake", "garlic powder", "onion powder", "oregano", "dried oregano", "dried thyme",
		"dried dill", "dried basil", "dried parsley", "dried herbs", "garam masala", "curry powder",
		"cinnamon", "cinnamon stick", "nutmeg", "coriander", "allspice", "clove", "cardamom", "caraway",
		"fennel seed", "mustard seed", "saffron", "sumac", "ground ginger", "sesame seed", "poppy seed",
		"bay leaf", "vanilla", "baking powder", "baking soda", "cream of tartar", "italian seasoning",
		"seasoning", "spice", "bouillon",
	},
	"Condiments": {
		"mayonnaise", "mustard", "dijon", "ketchup", "soy sauce", "tamari", "worcestershire", "hot sauce",
		"sriracha", "salsa", "balsamic", "balsamic glaze", "red wine vinegar", "vinegar", "mirin", "honey",
		"maple syrup", "syrup", "molasses", "miso", "white miso paste", "sesame oil", "fish sauce",
		"oyster sauce", "hoisin", "teriyaki", "bbq sauce", "barbecue sauce", "sauce", "tahini", "jam",
		"jelly", "dressing", "vinaigrette", "aioli", "ranch", "relish", "chutney", "gochujang", "wasabi",
		"horseradish", "hummus", "curry paste", "olive", "kalamata", "pickle", "caper",
	},
	"Pantry": {
		"flour", "sugar", "brown sugar", "powdered sugar", "rice", "arborio", "pasta", "spaghetti",
		"linguine", "penne", "macaroni", "noodle", "egg noodle", "ramen", "couscous", "quinoa", "barley",
		"bulgur", "polenta", "cornmeal", "grits", "oat", "rolled oat", "granola", "cereal", "olive oil",
		"oil", "neutral oil", "vegetable oil", "canola oil", "coconut oil", "coconut milk", "coconut cream",
		"broth", "stock", "vegetable broth", "dashi", "wakame", "lentil", "red lentil", "chickpea", "bean",
		"black bean", "crushed tomato", "diced tomato", "canned tomato", "tomato sauce", "tomato paste",
		"pasta sauce", "marinara", "pesto", "peanut butter", "almond butter", "tofu", "silken tofu",
		"tempeh", "water", "coconut", "nut", "almond", "walnut", "pecan", "cashew", "peanut", "pistachio",
		"seed", "chia", "flax", "cornstarch", "yeast", "gelatin", "chocolate", "chocolate chip", "cocoa",
		"raisin", "date", "breadcrumbs", "panko", "oats",
	},
	"Beverages": {
		"wine", "white wine", "red wine", "beer", "coffee", "tea", "juice", "orange juice", "soda", "cola",
		"sparkling water", "seltzer", "lemonade", "kombucha", "whiskey", "vodka", "rum", "brandy",
	},
	"Snacks": {
		"chip", "tortilla chip", "potato chip", "cracker", "pretzel", "popcorn", "cookie", "granola bar",
		"candy",
	},
	"Household": {
		"paper towel", "toilet paper", "napkin", "foil", "aluminum foil", "plastic wrap", "parchment",
		"trash bag", "garbage bag", "dish soap", "detergent", "sponge", "soap", "tissue", "battery",
		"light bulb", "zip bag", "sandwich bag",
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
// whole words inside name, and the phrase length (0 when nothing matched).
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

// classify returns the aisle for words and whether something actually matched
// (false means the Pantry fallback was used).
func classify(name string, aisles map[string]string) (string, bool) {
	words := tokenize(name)
	mine, mineLen := matchLongest(words, confPhrases(aisles))
	builtin, builtinLen := matchLongest(words, builtinAisles)
	switch {
	case mineLen > 0 && mineLen >= builtinLen:
		return mine, true
	case len(words) > 0 && words[0] == "frozen":
		return "Frozen", true
	case len(words) > 0 && words[0] == "canned":
		return "Pantry", true
	case builtinLen > 0:
		return builtin, true
	}
	return fallbackAisle, false
}
