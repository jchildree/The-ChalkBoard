package recipes

import (
	"context"
	"regexp"
	"strings"

	"github.com/jackc/pgx/v5"
)

// Cuisine, protein and allergens are blank on most library and community
// recipes: the real information sits in the ingredients. This file infers them
// from the recipe text so the Browse & Import filters and the allergen check
// have something to work with. The keyword lists are the single source for both
// the inference below and the Dietary filter query (see dietFilter).
//
// ponytail: keyword matching, not NLP. Add a word to a list when a recipe is
// misread; swap in a model only if the lists stop scaling.

// categoryLabels are course names the library stored in the cuisine column.
var categoryLabels = map[string]bool{
	"desserts": true, "sides": true, "main": true, "sauces & dressings": true,
	"cookies & bars": true, "breads": true, "breakfast": true, "soups & stews": true,
	"lunches": true, "beverages": true,
}

func isCategoryLabel(s string) bool { return categoryLabels[strings.ToLower(strings.TrimSpace(s))] }

// alts are |-joined words and phrases, lower case. goRe wraps them as whole words.
func goRe(alts string) *regexp.Regexp { return regexp.MustCompile(`(?i)\b(?:` + alts + `)\b`) }

// pgWords wraps alts for a Postgres regex (\b means backspace there, so use
// letter boundaries instead). Matches against lower-cased text.
func pgWords(alts string) string { return "(^|[^a-z])(" + alts + ")([^a-z]|$)" }

var cuisines = []struct {
	name string
	re   *regexp.Regexp
}{
	{"Italian", goRe(`pasta|spaghetti|penne|lasagn[ae]|risotto|parmesan|parmigiano|mozzarella|ricotta|pesto|marinara|gnocchi|prosciutto|pancetta|focaccia|ciabatta|tiramisu|bruschetta|carbonara|fettuccine|linguine|ravioli|italian|bolognese|alfredo|cannoli|biscotti|polenta`)},
	{"Mexican", goRe(`tortillas?|salsa|jalapenos?|jalape\x{f1}os?|tacos?|burritos?|enchiladas?|quesadillas?|chipotle|guacamole|tomatillos?|queso|chorizo|fajitas?|pico de gallo|nachos?|mexican|tamales?|refried beans`)},
	{"Asian", goRe(`soy sauce|sesame oil|teriyaki|miso|sushi|ramen|tofu|curry|thai|rice vinegar|hoisin|sriracha|fish sauce|lemongrass|bok choy|kimchi|pad thai|tempura|wasabi|gochujang|mirin|szechuan|stir[- ]fry|chinese|japanese|korean|vietnamese|dumplings?|pho|wonton|lo mein|fried rice|satay|dim sum`)},
	{"Mediterranean", goRe(`feta|hummus|tahini|falafel|couscous|pita|tzatziki|za'atar|greek|halloumi|kalamata|baba ganoush|tabbouleh|harissa|moroccan|shawarma|gyros?|souvlaki|mediterranean`)},
	{"American", goRe(`burgers?|bbq|barbecue|mac and cheese|macaroni and cheese|meatloaf|cornbread|brownies?|pancakes?|buffalo|coleslaw|pot roast|apple pie|hot dogs?|biscuits and gravy|chili con carne|american|sloppy joes?|fried chicken|cobbler`)},
}

func inferCuisine(text string) string {
	best, bestN := "", 0
	for _, c := range cuisines {
		if n := len(c.re.FindAllString(text, -1)); n > bestN {
			best, bestN = c.name, n
		}
	}
	return best
}

var (
	poultryRe = goRe(`chicken|turkey|duck`)
	beefRe    = goRe(`beef|steaks?|brisket|sirloin|veal|ribeye|meatballs?`)
	porkRe    = goRe(`pork|bacon|ham|sausages?|prosciutto|pancetta|chorizo|pepperoni`)
	fishRe    = goRe(`fish|salmon|tuna|cod|tilapia|halibut|trout|shrimps?|prawns?|crab|lobster|scallops?|clams?|mussels?|oysters?|anchov(?:y|ies)|sardines?|haddock`)
	// Condiments that name an animal but do not make a dish a meat dish.
	notMeatRe = goRe(`fish sauce|oyster sauce`)
	// Animal products that rule out vegan.
	animalRe = goRe(`eggs?|milk|butter|cheese|cream|yogh?urt|honey|gelatin|mayonnaise|ghee|whey|lard`)
	// Plant products that share a word with the above.
	plantRe = goRe(`coconut milk|almond milk|soy milk|oat milk|peanut butter|almond butter|cashew butter|cocoa butter|coconut cream|cream of tartar|coconut butter`)
)

func inferProtein(text string) string {
	text = notMeatRe.ReplaceAllString(text, " ")
	best, bestN := "", 0
	for _, p := range []struct {
		name string
		re   *regexp.Regexp
	}{{"Chicken", poultryRe}, {"Beef", beefRe}, {"Pork", porkRe}, {"Fish", fishRe}} {
		if n := len(p.re.FindAllString(text, -1)); n > bestN {
			best, bestN = p.name, n
		}
	}
	if best != "" {
		return best
	}
	if animalRe.MatchString(plantRe.ReplaceAllString(text, " ")) {
		return "Vegetarian"
	}
	return "Vegan"
}

// Allergen names match the app's canonical list. safe is removed before excl is tested.
type wordList struct{ safe, excl string }

const glutenAlts = `flour|wheat|bread|breadcrumbs?|panko|pasta|spaghetti|macaroni|noodles?|couscous|semolina|bulgur|farro|orzo|tortillas?|pita|crackers?|pizza dough|dough|buns?|cakes?|cookies?|biscuits?|pretzels?|soy sauce|beer|barley|rye|malt|seitan`
const glutenSafe = `rice flour|almond flour|coconut flour|corn flour|cornflour|chickpea flour|gluten free flour|gluten-free flour|rice noodles?|corn tortillas?`
const milkAlts = `milk|buttermilk|butter|cheese|cream|yogh?urt|ghee|whey|custard|ice cream|half and half|parmesan|mozzarella|ricotta|paneer`
const milkSafe = `coconut milk|almond milk|soy milk|oat milk|rice milk|peanut butter|almond butter|cashew butter|cocoa butter|coconut butter|coconut cream|cream of tartar`
const nutAlts = `almonds?|walnuts?|pecans?|cashews?|pistachios?|hazelnuts?|macadamias?|pine nuts?|nuts?|nutella|marzipan|praline`
const peanutAlts = `peanuts?|peanut butter`
const lowCarbAlts = `sugar|flour|rice|pasta|spaghetti|macaroni|noodles?|bread|breadcrumbs?|potatoes?|oats?|oatmeal|cornstarch|corn starch|honey|syrup|tortillas?|couscous|quinoa|cereal|cakes?|cookies?|pies?|brownies?|dough|buns?|crackers?|pretzels?|molasses`

var allergenTable = []struct {
	name string
	wordList
}{
	{"milk", wordList{milkSafe, milkAlts}},
	{"egg", wordList{``, `eggs?|mayonnaise|meringue`}},
	{"peanut", wordList{``, peanutAlts}},
	{"tree nut", wordList{`nutmeg|butternut|coconut|water chestnuts?|peanuts?|peanut butter`, nutAlts}},
	{"soy", wordList{``, `soy|soya|tofu|edamame|miso|tempeh|soy sauce|soybeans?`}},
	{"wheat", wordList{glutenSafe, glutenAlts}},
	{"fish", wordList{`fish sauce`, `fish|salmon|tuna|cod|tilapia|halibut|trout|anchov(?:y|ies)|sardines?|haddock`}},
	{"shellfish", wordList{``, `shrimps?|prawns?|crab|lobster|scallops?|clams?|mussels?|oysters?|crawfish|crayfish`}},
	{"sesame", wordList{``, `sesame|tahini`}},
}

func inferAllergens(text string) []string {
	var out []string
	for _, a := range allergenTable {
		t := text
		if a.safe != "" {
			t = goRe(a.safe).ReplaceAllString(t, " ")
		}
		if goRe(a.excl).MatchString(t) {
			out = append(out, a.name)
		}
	}
	return out
}

// dietFilter returns the Postgres regexes for a Dietary chip: text matching
// excl (after removing safe) does not suit the diet. ok is false for a name it
// does not know, which the caller treats as no filter.
func dietFilter(diet string) (safe, excl string, ok bool) {
	var s, e string
	switch strings.ToLower(strings.TrimSpace(diet)) {
	case "gluten-free":
		s, e = glutenSafe, glutenAlts
	case "dairy-free":
		s, e = milkSafe, milkAlts
	case "nut-free":
		s, e = `nutmeg|butternut|coconut|water chestnuts?`, nutAlts+`|`+peanutAlts
	case "low-carb":
		s, e = ``, lowCarbAlts
	default:
		return "", "", false
	}
	if s == "" {
		s = "zzznosuchword"
	}
	return pgWords(s), pgWords(e), true
}

// tagsFor fills the blank cuisine, protein and allergens of one recipe. Values
// the user or the importer already set are kept, except a course label in the
// cuisine column, which is replaced when a real cuisine can be read.
func tagsFor(title, cuisine, protein, allergens, ingredients, cookSource string) (string, string, string) {
	if cuisine != "" && !isCategoryLabel(cuisine) && protein != "" && allergens != "" {
		return cuisine, protein, allergens
	}
	var names []string
	if parsed, err := Parse(cookSource); err == nil {
		for _, ing := range parsed.Ingredients {
			names = append(names, ing.Name)
		}
	}
	text := strings.ToLower(strings.Join(names, " ") + " " + ingredients)

	if cuisine == "" || isCategoryLabel(cuisine) {
		if c := inferCuisine(strings.ToLower(title+" "+title) + " " + text); c != "" {
			cuisine = c
		}
	}
	if protein == "" {
		protein = inferProtein(strings.ToLower(title) + " " + text)
	}
	if allergens == "" {
		allergens = strings.Join(inferAllergens(text), "\n")
	}
	return cuisine, protein, allergens
}

// fillTags applies tagsFor to a recipe being saved.
func fillTags(m *Recipe) {
	m.Cuisine, m.Protein, m.Allergens = tagsFor(m.Title, m.Cuisine, m.Protein, m.Allergens, m.Ingredients, m.CookSource)
}

// BackfillTags fills the blank cuisine, protein and allergens already stored,
// across every household and the library. Like BackfillCookSource it connects as
// the owner role (RLS-exempt) and is safe to run at every boot: a row is
// written only when something changes, and then its row_version moves so phones
// pick it up on their next sync.
func BackfillTags(ctx context.Context, databaseURL string) error {
	conn, err := pgx.Connect(ctx, databaseURL)
	if err != nil {
		return err
	}
	defer conn.Close(ctx)

	rows, err := conn.Query(ctx, `SELECT id, title, cuisine, protein, allergens, ingredients, cook_source
FROM recipes
WHERE NOT deleted AND (cuisine = '' OR protein = '' OR allergens = '' OR lower(cuisine) = ANY($1))`, categoryList())
	if err != nil {
		return err
	}
	type change struct{ id, cuisine, protein, allergens string }
	var changes []change
	for rows.Next() {
		var id, title, cuisine, protein, allergens, ingredients, cook string
		if err := rows.Scan(&id, &title, &cuisine, &protein, &allergens, &ingredients, &cook); err != nil {
			rows.Close()
			return err
		}
		c, p, a := tagsFor(title, cuisine, protein, allergens, ingredients, cook)
		if c != cuisine || p != protein || a != allergens {
			changes = append(changes, change{id, c, p, a})
		}
	}
	rows.Close()
	if err := rows.Err(); err != nil {
		return err
	}

	for _, ch := range changes {
		if _, err := conn.Exec(ctx,
			`UPDATE recipes SET cuisine = $2, protein = $3, allergens = $4, row_version = nextval('recipe_row_version_seq') WHERE id = $1`,
			ch.id, ch.cuisine, ch.protein, ch.allergens,
		); err != nil {
			return err
		}
	}
	return nil
}

func categoryList() []string {
	out := make([]string, 0, len(categoryLabels))
	for k := range categoryLabels {
		out = append(out, k)
	}
	return out
}
