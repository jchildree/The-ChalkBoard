-- Household pantry, shared by every member: synced through one endpoint with one cursor
-- (see internal/pantry). Whole-row last-write-wins on updated_ts, mirroring workouts (0032).

CREATE SEQUENCE pantry_row_version_seq;

CREATE TABLE pantry_items (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    name         text NOT NULL DEFAULT '',
    category     text NOT NULL DEFAULT '',
    quantity     integer NOT NULL DEFAULT 0,
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

CREATE INDEX pantry_items_hh_rowver ON pantry_items (household_id, row_version);

ALTER TABLE pantry_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE pantry_items FORCE  ROW LEVEL SECURITY;

CREATE POLICY pantry_item_isolation ON pantry_items
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON pantry_items TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE pantry_row_version_seq TO chalkboard_app;
