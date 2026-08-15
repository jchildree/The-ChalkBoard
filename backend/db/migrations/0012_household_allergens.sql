-- Household allergen avoid-list: one shared setting per household, single-row
-- last-write-wins on updated_ts (no row_version cursor; one row keyed by
-- household). allergens is newline-joined text (the client joins/splits).

CREATE TABLE household_allergens (
    household_id uuid PRIMARY KEY REFERENCES households (id) ON DELETE CASCADE,
    allergens    text NOT NULL DEFAULT '',
    updated_ts   bigint NOT NULL DEFAULT 0
);

ALTER TABLE household_allergens ENABLE ROW LEVEL SECURITY;
ALTER TABLE household_allergens FORCE  ROW LEVEL SECURITY;

CREATE POLICY household_allergen_isolation ON household_allergens
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON household_allergens TO chalkboard_app;
