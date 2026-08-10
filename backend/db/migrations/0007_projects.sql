-- M9 projects slice: the projects aggregate is three household-scoped tables
-- (projects, project_steps, project_supply_items) synced together through ONE
-- endpoint with ONE shared cursor (see internal/projects).
--
-- Merge model (enforced in Go): whole-row last-write-wins on a single updated_ts
-- per row (NOT per-field). An incoming row wins only when its updated_ts is
-- strictly newer than the stored row's (new rows always apply). All three tables
-- share ONE project_row_version_seq so a single monotonic cursor covers the
-- whole aggregate; the pull returns every row of all three with row_version >
-- since and the cursor is the max row_version across all three.

CREATE SEQUENCE project_row_version_seq;

CREATE TABLE projects (
    id                 uuid PRIMARY KEY,
    household_id       uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    name               text NOT NULL DEFAULT '',
    budget_spent_cents integer NOT NULL DEFAULT 0,
    budget_total_cents integer NOT NULL DEFAULT 0,
    updated_ts         bigint NOT NULL DEFAULT 0,
    deleted            boolean NOT NULL DEFAULT false,
    row_version        bigint NOT NULL
);

CREATE TABLE project_steps (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    project_id   uuid NOT NULL,
    name         text NOT NULL DEFAULT '',
    note         text NOT NULL DEFAULT '',
    done         boolean NOT NULL DEFAULT false,
    order_idx    integer NOT NULL DEFAULT 0,
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

CREATE TABLE project_supply_items (
    id              uuid PRIMARY KEY,
    household_id    uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    project_id      uuid NOT NULL,
    name            text NOT NULL DEFAULT '',
    quantity        integer NOT NULL DEFAULT 1,
    grocery_item_id text,
    updated_ts      bigint NOT NULL DEFAULT 0,
    deleted         boolean NOT NULL DEFAULT false,
    row_version     bigint NOT NULL
);

-- The pull query filters household_id then scans row_version > since in order.
CREATE INDEX projects_hh_rowver ON projects (household_id, row_version);
CREATE INDEX project_steps_hh_rowver ON project_steps (household_id, row_version);
CREATE INDEX project_supply_items_hh_rowver ON project_supply_items (household_id, row_version);

-- FORCE so RLS applies even to the table-owning superuser the API connects as.
ALTER TABLE projects ENABLE ROW LEVEL SECURITY;
ALTER TABLE projects FORCE  ROW LEVEL SECURITY;
ALTER TABLE project_steps ENABLE ROW LEVEL SECURITY;
ALTER TABLE project_steps FORCE  ROW LEVEL SECURITY;
ALTER TABLE project_supply_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE project_supply_items FORCE  ROW LEVEL SECURITY;

CREATE POLICY project_isolation ON projects
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

CREATE POLICY project_step_isolation ON project_steps
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

CREATE POLICY project_supply_item_isolation ON project_supply_items
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON projects TO chalkboard_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON project_steps TO chalkboard_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON project_supply_items TO chalkboard_app;

-- 0002 already grants USAGE/SELECT on ALL SEQUENCES in public; grant explicitly
-- too so this migration stands on its own if the blanket grant is ever narrowed.
GRANT USAGE, SELECT ON SEQUENCE project_row_version_seq TO chalkboard_app;
