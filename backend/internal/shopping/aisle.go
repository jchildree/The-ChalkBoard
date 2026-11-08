package shopping

import "strings"

// DefaultAisleConf is the seed aisle map returned for households that have not
// stored their own. Format is Cooklang aisle.conf: [Category] headers with one
// ingredient synonym per line.
const DefaultAisleConf = `[Produce]
onion
garlic
tomato
potato
carrot
lettuce
apple
banana
lemon
spinach

[Dairy]
milk
butter
cheese
yogurt
cream
egg
eggs

[Meat]
chicken
beef
pork
bacon
sausage
ground beef

[Bakery]
bread
bagel
tortilla
baguette

[Pantry]
flour
sugar
salt
pepper
rice
pasta
olive oil
oil
vinegar
canned tomatoes

[Frozen]
frozen peas
ice cream
frozen berries
`

// ParseAisleConf maps each ingredient synonym (lowercased, trimmed) under a
// [Category] header to that category. Blank lines and # comments are ignored.
func ParseAisleConf(conf string) map[string]string {
	out := make(map[string]string)
	var category string
	for _, line := range strings.Split(conf, "\n") {
		line = strings.TrimSpace(line)
		if line == "" || strings.HasPrefix(line, "#") {
			continue
		}
		if strings.HasPrefix(line, "[") && strings.HasSuffix(line, "]") {
			category = strings.TrimSpace(line[1 : len(line)-1])
			continue
		}
		if category == "" {
			continue
		}
		out[strings.ToLower(line)] = category
	}
	return out
}

// CategoryFor returns the aisle for an ingredient. A household's own aisle map
// wins (exact name first, then its longest phrase inside the name), then the
// built-in dictionary, and anything unrecognised lands in Pantry, never "Other".
func CategoryFor(name string, aisles map[string]string) string {
	if c, ok := aisles[strings.ToLower(strings.TrimSpace(name))]; ok {
		return c
	}
	words := tokenize(name)
	mine, mineLen := matchLongest(words, confPhrases(aisles))
	builtin, builtinLen := matchLongest(words, builtinAisles)
	if mineLen > 0 && mineLen >= builtinLen {
		return mine
	}
	if builtinLen > 0 {
		return builtin
	}
	return fallbackAisle
}
