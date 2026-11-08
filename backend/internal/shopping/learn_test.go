package shopping

import "testing"

func TestAssignAisleMovesAndCreates(t *testing.T) {
	conf := "[Dairy]\nmilk\nsour cream\n\n[Pantry]\nrice\n"

	got := ParseAisleConf(AssignAisle(conf, "Sour Cream", "Snacks"))
	if got["sour cream"] != "Snacks" || got["milk"] != "Dairy" || got["rice"] != "Pantry" {
		t.Fatalf("move to new aisle: %+v", got)
	}

	got = ParseAisleConf(AssignAisle(conf, "oats", "pantry"))
	if got["oats"] != "Pantry" {
		t.Fatalf("append to existing aisle, case-insensitive: %+v", got)
	}

	got = ParseAisleConf(AssignAisle("", "kale", "Produce"))
	if got["kale"] != "Produce" {
		t.Fatalf("empty conf: %+v", got)
	}

	if AssignAisle(conf, "  ", "Pantry") != conf || AssignAisle(conf, "x", "") != conf {
		t.Fatal("blank name or aisle must leave conf unchanged")
	}
}

func TestAssignAisleDoesNotDuplicate(t *testing.T) {
	once := AssignAisle("[Dairy]\nmilk\n", "milk", "Dairy")
	twice := AssignAisle(once, "milk", "Dairy")
	if once != twice {
		t.Fatalf("not idempotent:\n%q\n%q", once, twice)
	}
}
