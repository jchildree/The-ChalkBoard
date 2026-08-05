package syncengine

// Item is the wire and storage shape of a syncable grocery item. Every mutable
// field carries its own client wall-clock millisecond stamp (*Ts) used for
// per-field last-write-wins. RowVersion is server-assigned; clients send 0.
type Item struct {
	ID         string `json:"id"`
	Name       string `json:"name"`
	NameTs     int64  `json:"name_ts"`
	Checked    bool   `json:"checked"`
	CheckedTs  int64  `json:"checked_ts"`
	Quantity   int    `json:"quantity"`
	QuantityTs int64  `json:"quantity_ts"`
	Deleted    bool   `json:"deleted"`
	DeletedTs  int64  `json:"deleted_ts"`
	RowVersion int64  `json:"row_version"`
}

// mergeItem folds an incoming mutation into a stored row using per-field
// last-write-wins on each field's timestamp. It returns the merged row and
// whether any field actually changed (a caller advances row_version only then).
func mergeItem(stored, incoming Item) (Item, bool) {
	merged := stored
	changed := false

	if incoming.NameTs > stored.NameTs {
		merged.Name = incoming.Name
		merged.NameTs = incoming.NameTs
		changed = true
	}

	// Concurrent-shopper tie rule: on an exact checked_ts tie, checked=true
	// wins so two offline shoppers never clobber each other's check-off.
	if incoming.CheckedTs > stored.CheckedTs ||
		(incoming.CheckedTs == stored.CheckedTs && incoming.Checked && !stored.Checked) {
		if merged.Checked != incoming.Checked || merged.CheckedTs != incoming.CheckedTs {
			changed = true
		}
		merged.Checked = incoming.Checked
		merged.CheckedTs = incoming.CheckedTs
	}

	if incoming.QuantityTs > stored.QuantityTs {
		merged.Quantity = incoming.Quantity
		merged.QuantityTs = incoming.QuantityTs
		changed = true
	}

	if incoming.DeletedTs > stored.DeletedTs {
		merged.Deleted = incoming.Deleted
		merged.DeletedTs = incoming.DeletedTs
		changed = true
	}

	return merged, changed
}
