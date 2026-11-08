package shopping

import "testing"

const testConf = `# a comment
[Produce]
onion
Garlic

[Dairy]
milk
butter
`

func TestParseAisleConf(t *testing.T) {
	m := ParseAisleConf(testConf)
	if m["onion"] != "Produce" {
		t.Fatalf("onion = %q, want Produce", m["onion"])
	}
	if m["garlic"] != "Produce" {
		t.Fatalf("garlic (case-folded) = %q, want Produce", m["garlic"])
	}
	if m["milk"] != "Dairy" || m["butter"] != "Dairy" {
		t.Fatalf("dairy map wrong: %+v", m)
	}
	if _, ok := m["#"]; ok {
		t.Fatal("comment line leaked into map")
	}
	if len(m) != 4 {
		t.Fatalf("expected 4 entries, got %d: %+v", len(m), m)
	}
}

func TestCategoryFor(t *testing.T) {
	m := ParseAisleConf(testConf)
	if got := CategoryFor("Onion", m); got != "Produce" {
		t.Fatalf("CategoryFor Onion = %q, want Produce", got)
	}
	if got := CategoryFor("dragonfruit", m); got != "Pantry" {
		t.Fatalf("CategoryFor unknown = %q, want Pantry", got)
	}
}
