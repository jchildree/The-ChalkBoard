package syncengine

import "testing"

func TestMergePerFieldLWW(t *testing.T) {
	stored := Item{
		ID:     "a",
		Name:   "milk", NameTs: 100,
		Checked: false, CheckedTs: 100,
		Quantity: 1, QuantityTs: 100,
		Deleted: false, DeletedTs: 100,
	}
	incoming := Item{
		ID:     "a",
		Name:   "almond milk", NameTs: 200,
		Checked: false, CheckedTs: 50,
		Quantity: 3, QuantityTs: 50,
		Deleted: false, DeletedTs: 50,
	}

	merged, changed := mergeItem(stored, incoming)
	if !changed {
		t.Fatal("expected changed=true")
	}
	if merged.Name != "almond milk" || merged.NameTs != 200 {
		t.Fatalf("name should adopt newer ts: got %q@%d", merged.Name, merged.NameTs)
	}
	if merged.Quantity != 1 || merged.QuantityTs != 100 {
		t.Fatalf("quantity should keep stored (newer ts): got %d@%d", merged.Quantity, merged.QuantityTs)
	}
}

func TestMergeNoChangeWhenOlder(t *testing.T) {
	stored := Item{ID: "a", Name: "milk", NameTs: 100, QuantityTs: 100, CheckedTs: 100, DeletedTs: 100}
	incoming := Item{ID: "a", Name: "old", NameTs: 50, QuantityTs: 50, CheckedTs: 50, DeletedTs: 50}

	_, changed := mergeItem(stored, incoming)
	if changed {
		t.Fatal("expected changed=false when all incoming ts are older")
	}
}

func TestMergeCheckedTieTrueWins(t *testing.T) {
	stored := Item{ID: "a", Checked: false, CheckedTs: 500}
	incoming := Item{ID: "a", Checked: true, CheckedTs: 500}

	merged, changed := mergeItem(stored, incoming)
	if !changed {
		t.Fatal("expected changed=true on checked tie flipping to true")
	}
	if !merged.Checked {
		t.Fatal("checked=true must win an exact checked_ts tie")
	}

	stored2 := Item{ID: "a", Checked: true, CheckedTs: 500}
	incoming2 := Item{ID: "a", Checked: false, CheckedTs: 500}
	merged2, changed2 := mergeItem(stored2, incoming2)
	if changed2 {
		t.Fatal("checked=false must NOT win a tie against stored checked=true")
	}
	if !merged2.Checked {
		t.Fatal("stored checked=true must survive a false tie")
	}
}

func TestMergeTombstone(t *testing.T) {
	stored := Item{ID: "a", Name: "milk", NameTs: 100, Deleted: false, DeletedTs: 100}
	incoming := Item{ID: "a", Deleted: true, DeletedTs: 200}

	merged, changed := mergeItem(stored, incoming)
	if !changed {
		t.Fatal("expected changed=true for newer deleted_ts")
	}
	if !merged.Deleted || merged.DeletedTs != 200 {
		t.Fatalf("tombstone should apply: deleted=%v@%d", merged.Deleted, merged.DeletedTs)
	}
	if merged.Name != "milk" {
		t.Fatal("deletion is a tombstone; other fields untouched")
	}
}

func TestMergeIdempotentReplay(t *testing.T) {
	stored := Item{ID: "a", Name: "milk", NameTs: 100, CheckedTs: 100, QuantityTs: 100, DeletedTs: 100}

	_, changed := mergeItem(stored, stored)
	if changed {
		t.Fatal("replaying an identical row must report changed=false")
	}
}
