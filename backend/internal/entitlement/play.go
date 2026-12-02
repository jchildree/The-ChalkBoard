package entitlement

import (
	"context"
	"errors"
	"net/http"
	"time"

	"google.golang.org/api/androidpublisher/v3"
	"google.golang.org/api/googleapi"
	"google.golang.org/api/option"
)

const PlusProduct = "plus"

var ErrInvalid = errors.New("purchase token not recognised by Google Play")

type Purchase struct {
	Entitled  bool
	ExpiresMs int64
}

type Verifier func(ctx context.Context, token string) (Purchase, error)

// Cancelled subscriptions keep access until they expire; a grace period keeps it
// while Google retries the payment.
func entitledState(state string) bool {
	switch state {
	case "SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_CANCELED", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD":
		return true
	}
	return false
}

func toPurchase(p *androidpublisher.SubscriptionPurchaseV2, now time.Time) Purchase {
	var out Purchase
	for _, li := range p.LineItems {
		if li.ProductId != PlusProduct {
			continue
		}
		exp, err := time.Parse(time.RFC3339, li.ExpiryTime)
		if err != nil {
			continue
		}
		if ms := exp.UnixMilli(); ms > out.ExpiresMs {
			out.ExpiresMs = ms
		}
	}
	out.Entitled = entitledState(p.SubscriptionState) && out.ExpiresMs > now.UnixMilli()
	return out
}

func NewPlayVerifier(ctx context.Context, keyJSON []byte, packageName string) (Verifier, error) {
	svc, err := androidpublisher.NewService(ctx, option.WithCredentialsJSON(keyJSON))
	if err != nil {
		return nil, err
	}
	return func(ctx context.Context, token string) (Purchase, error) {
		p, err := svc.Purchases.Subscriptionsv2.Get(packageName, token).Context(ctx).Do()
		var apiErr *googleapi.Error
		if errors.As(err, &apiErr) && (apiErr.Code == http.StatusBadRequest || apiErr.Code == http.StatusNotFound || apiErr.Code == http.StatusGone) {
			return Purchase{}, ErrInvalid
		}
		if err != nil {
			return Purchase{}, err
		}
		out := toPurchase(p, time.Now())
		// Google refunds a purchase that is not acknowledged within three days.
		if out.Entitled && p.AcknowledgementState == "ACKNOWLEDGEMENT_STATE_PENDING" {
			req := &androidpublisher.SubscriptionPurchasesAcknowledgeRequest{}
			if err := svc.Purchases.Subscriptions.Acknowledge(packageName, PlusProduct, token, req).Context(ctx).Do(); err != nil {
				return Purchase{}, err
			}
		}
		return out, nil
	}, nil
}
