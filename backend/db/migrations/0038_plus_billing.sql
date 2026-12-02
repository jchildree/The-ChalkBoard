-- Plus is now granted only from a purchase Google Play confirms. Rows made by the
-- old unchecked verify endpoint carry no token and are reset to the free plan.
ALTER TABLE entitlement
    ADD COLUMN purchase_token text,
    ADD COLUMN expires_ts bigint NOT NULL DEFAULT 0;

UPDATE entitlement SET plan = 'free', status = 'inactive';

CREATE UNIQUE INDEX entitlement_purchase_token_key
    ON entitlement (purchase_token) WHERE purchase_token IS NOT NULL;
