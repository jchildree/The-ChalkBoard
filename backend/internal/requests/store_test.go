package requests

import "testing"

func TestKidChangesStatus(t *testing.T) {
	cases := []struct {
		name   string
		m      Request
		stored Request
		found  bool
		want   bool
	}{
		{"new pending", Request{Status: "pending"}, Request{}, false, false},
		{"new approved", Request{Status: "approved"}, Request{}, false, true},
		{"new declined", Request{Status: "declined"}, Request{}, false, true},
		{"edit text keeps pending", Request{Status: "pending"}, Request{Status: "pending"}, true, false},
		{"approve pending", Request{Status: "approved"}, Request{Status: "pending"}, true, true},
		{"reopen approved", Request{Status: "pending"}, Request{Status: "approved"}, true, true},
		{"edit text keeps approved", Request{Status: "approved"}, Request{Status: "approved"}, true, false},
	}
	for _, c := range cases {
		if got := kidChangesStatus(c.m, c.stored, c.found); got != c.want {
			t.Errorf("%s: got %v want %v", c.name, got, c.want)
		}
	}
}
