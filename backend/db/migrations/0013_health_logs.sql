-- Health logs: pet-walk and weight entries synced per-row (whole-row LWW on
-- updated_ts, own row_version seq + cursor), mirroring recipes (0008).

CREATE SEQUENCE walk_row_version_seq;

CREATE TABLE walk_entries (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    day          text NOT NULL DEFAULT '',
    miles        double precision NOT NULL DEFAULT 0,
    logged_at    bigint NOT NULL DEFAULT 0,
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

CREATE INDEX walk_entries_hh_rowver ON walk_entries (household_id, row_version);

ALTER TABLE walk_entries ENABLE ROW LEVEL SECURITY;
ALTER TABLE walk_entries FORCE  ROW LEVEL SECURITY;

CREATE POLICY walk_entry_isolation ON walk_entries
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON walk_entries TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE walk_row_version_seq TO chalkboard_app;

CREATE SEQUENCE weight_row_version_seq;

CREATE TABLE weight_entries (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    weight_lbs   double precision NOT NULL DEFAULT 0,
    logged_at    bigint NOT NULL DEFAULT 0,
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

CREATE INDEX weight_entries_hh_rowver ON weight_entries (household_id, row_version);

ALTER TABLE weight_entries ENABLE ROW LEVEL SECURITY;
ALTER TABLE weight_entries FORCE  ROW LEVEL SECURITY;

CREATE POLICY weight_entry_isolation ON weight_entries
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON weight_entries TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE weight_row_version_seq TO chalkboard_app;
