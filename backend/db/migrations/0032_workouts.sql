-- Household workout log: synced through one endpoint with one cursor (see internal/workouts).
-- Whole-row last-write-wins on updated_ts, mirroring tasks (0031).

CREATE SEQUENCE workout_row_version_seq;

CREATE TABLE workouts (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    name         text NOT NULL DEFAULT '',
    day          text NOT NULL DEFAULT '',
    minutes      integer NOT NULL DEFAULT 0,
    notes        text NOT NULL DEFAULT '',
    logged_at    bigint NOT NULL DEFAULT 0,
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

CREATE INDEX workouts_hh_rowver ON workouts (household_id, row_version);

ALTER TABLE workouts ENABLE ROW LEVEL SECURITY;
ALTER TABLE workouts FORCE  ROW LEVEL SECURITY;

CREATE POLICY workout_isolation ON workouts
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON workouts TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE workout_row_version_seq TO chalkboard_app;
