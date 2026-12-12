package recipes

import (
	"regexp"
	"strings"
	"testing"
)

func TestTagsForFillsBlanks(t *testing.T) {
	cook := "Simmer @chicken breast{500%g} with @curry powder{2%tbsp}, @yogurt{1%cup} and @tomato{2}.\n"
	c, p, a := tagsFor("Chicken Tikka Masala", "Main", "", "", "", cook)
	if c != "Asian" || p != "Chicken" || a != "milk" {
		t.Fatalf("got %q %q %q", c, p, a)
	}
}

func TestTagsForKeepsCategoryWhenNoCuisineFound(t *testing.T) {
	cook := "Mix @flour{2%cups}, @butter{1%cup}, @eggs{2} and @walnuts{1%cup}.\n"
	c, p, a := tagsFor("Chocolate Chip Cookies", "Cookies & bars", "", "", "", cook)
	if c != "Cookies & bars" || p != "Vegetarian" || a != "milk\negg\ntree nut\nwheat" {
		t.Fatalf("got %q %q %q", c, p, a)
	}
}

func TestTagsForKeepsSetValues(t *testing.T) {
	c, p, a := tagsFor("X", "Italian", "Beef", "milk", "", "")
	if c != "Italian" || p != "Beef" || a != "milk" {
		t.Fatalf("got %q %q %q", c, p, a)
	}
}

func excluded(diet, text string) bool {
	safe, excl, _ := dietFilter(diet)
	text = regexp.MustCompile("(?i)"+safe).ReplaceAllString(strings.ToLower(text), " ")
	return regexp.MustCompile("(?i)" + excl).MatchString(text)
}

func TestDietFilter(t *testing.T) {
	cases := []struct {
		diet, text string
		want       bool
	}{
		{"Gluten-free", "2 cups wheat flour", true},
		{"Gluten-free", "rice flour and eggs", false},
		{"Dairy-free", "coconut milk and rice", false},
		{"Dairy-free", "butter and salt", true},
		{"Nut-free", "nutmeg and butternut squash", false},
		{"Nut-free", "peanut butter", true},
		{"Low-carb", "chicken and spinach", false},
		{"Low-carb", "sugar and cream", true},
	}
	for _, c := range cases {
		if got := excluded(c.diet, c.text); got != c.want {
			t.Errorf("%s / %q = %v, want %v", c.diet, c.text, got, c.want)
		}
	}
	if _, _, ok := dietFilter("keto"); ok {
		t.Error("unknown diet should not filter")
	}
}
