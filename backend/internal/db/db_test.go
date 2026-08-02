package db

import "testing"

func TestValidRoleName(t *testing.T) {
	cases := map[string]bool{
		"chalkboard_app": true,
		"_underscore":    true,
		"Role123":        true,
		"app; DROP":      false,
		"1leading":       false,
		"":               false,
		"has space":      false,
		`quote"inside`:   false,
	}
	for name, want := range cases {
		if got := ValidRoleName(name); got != want {
			t.Errorf("ValidRoleName(%q) = %v, want %v", name, got, want)
		}
	}
}

func TestQuoteIdentEscapesEmbeddedQuotes(t *testing.T) {
	if got, want := quoteIdent(`a"b`), `"a""b"`; got != want {
		t.Errorf("quoteIdent(`a\"b`) = %q, want %q", got, want)
	}
	if got, want := quoteIdent("plain"), `"plain"`; got != want {
		t.Errorf("quoteIdent(plain) = %q, want %q", got, want)
	}
}
