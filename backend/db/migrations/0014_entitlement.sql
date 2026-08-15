-- Chalkboard Plus entitlement: one row per household recording plan + status.
-- Roles (admin/adult/kid) already land in 0010; this adds only the paid tier.

CREATE TABLE entitlement (
    household_id uuid PRIMARY KEY REFERENCES households (id) ON DELETE CASCADE,
    plan         text   NOT NULL DEFAULT 'free',
    status       text   NOT NULL DEFAULT 'inactive',
    updated_ts   bigint NOT NULL DEFAULT 0
);

ALTER TABLE entitlement ENABLE ROW LEVEL SECURITY;
ALTER TABLE entitlement FORCE  ROW LEVEL SECURITY;

CREATE POLICY entitlement_isolation ON entitlement
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON entitlement TO chalkboard_app;
