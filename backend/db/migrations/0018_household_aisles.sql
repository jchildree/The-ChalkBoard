-- household_aisles stores one Cooklang aisle.conf blob per household. The blob
-- maps ingredient synonyms to shopping categories; it is parsed in Go, not SQL.
-- An absent row means the household falls back to shopping.DefaultAisleConf.

CREATE TABLE household_aisles (
    household_id uuid PRIMARY KEY REFERENCES households (id) ON DELETE CASCADE,
    conf         text NOT NULL DEFAULT ''
);
ALTER TABLE household_aisles ENABLE ROW LEVEL SECURITY;
ALTER TABLE household_aisles FORCE  ROW LEVEL SECURITY;
CREATE POLICY household_aisles_isolation ON household_aisles
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);
GRANT SELECT, INSERT, UPDATE, DELETE ON household_aisles TO chalkboard_app;
