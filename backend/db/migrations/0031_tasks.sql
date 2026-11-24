-- Household tasks: synced through one endpoint with one cursor (see internal/tasks).
-- Whole-row last-write-wins on updated_ts, mirroring documents (0029).

CREATE SEQUENCE task_row_version_seq;

CREATE TABLE tasks (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    name         text NOT NULL DEFAULT '',
    note         text NOT NULL DEFAULT '',
    tag          text NOT NULL DEFAULT 'TODAY',
    done         boolean NOT NULL DEFAULT false,
    created_at   bigint NOT NULL DEFAULT 0,
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

CREATE INDEX tasks_hh_rowver ON tasks (household_id, row_version);

ALTER TABLE tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE tasks FORCE  ROW LEVEL SECURITY;

CREATE POLICY task_isolation ON tasks
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON tasks TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE task_row_version_seq TO chalkboard_app;
