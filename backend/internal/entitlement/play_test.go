package entitlement

import (
	"testing"
	"time"

	"google.golang.org/api/androidpublisher/v3"
)

func TestToPurchase(t *testing.T) {
	now := time.Date(2026, 12, 1, 0, 0, 0, 0, time.UTC)
	future := now.Add(24 * time.Hour).Format(time.RFC3339)
	past := now.Add(-time.Hour).Format(time.RFC3339)
	cases := []struct {
		name    string
		state   string
		product string
		expiry  string
		want    bool
	}{
		{"active", "SUBSCRIPTION_STATE_ACTIVE", "plus", future, true},
		{"cancelled but paid up", "SUBSCRIPTION_STATE_CANCELED", "plus", future, true},
		{"grace period", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD", "plus", future, true},
		{"on hold", "SUBSCRIPTION_STATE_ON_HOLD", "plus", future, false},
		{"expired state", "SUBSCRIPTION_STATE_EXPIRED", "plus", past, false},
		{"active but past expiry", "SUBSCRIPTION_STATE_ACTIVE", "plus", past, false},
		{"other product", "SUBSCRIPTION_STATE_ACTIVE", "other", future, false},
		{"bad expiry", "SUBSCRIPTION_STATE_ACTIVE", "plus", "soon", false},
	}
	for _, c := range cases {
		p := &androidpublisher.SubscriptionPurchaseV2{
			SubscriptionState: c.state,
			LineItems:         []*androidpublisher.SubscriptionPurchaseLineItem{{ProductId: c.product, ExpiryTime: c.expiry}},
		}
		if got := toPurchase(p, now).Entitled; got != c.want {
			t.Errorf("%s: entitled = %v, want %v", c.name, got, c.want)
		}
	}
}
