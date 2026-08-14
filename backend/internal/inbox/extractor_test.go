package inbox

import "testing"

func TestParseItemsExtractsJSONFromProse(t *testing.T) {
	text := "Here you go:\n{\"items\":[{\"name\":\"Eggs\",\"quantity\":1,\"unit\":\"dozen\",\"price_cents\":450}]}\nHope that helps."
	items, err := parseItems(text)
	if err != nil {
		t.Fatalf("parseItems: %v", err)
	}
	if len(items) != 1 || items[0].Name != "Eggs" || items[0].PriceCents != 450 {
		t.Fatalf("unexpected: %+v", items)
	}
}

func TestParseItemsRejectsNonJSON(t *testing.T) {
	if _, err := parseItems("no json here"); err == nil {
		t.Fatal("expected error for prose with no JSON object")
	}
}
