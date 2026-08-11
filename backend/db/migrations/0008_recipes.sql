-- M10 recipes slice: a single household-scoped table synced through ONE endpoint
-- with ONE cursor (see internal/recipes).
--
-- Merge model (enforced in Go): whole-row last-write-wins on a single updated_ts
-- per row (NOT per-field). An incoming row wins only when its updated_ts is
-- strictly newer than the stored row's (new rows always apply). Its own
-- recipe_row_version_seq drives a monotonic cursor; the pull returns every row
-- with row_version > since and the cursor is the max row_version.
--
-- ingredients/allergens are newline-joined text: the client joins/splits.

CREATE SEQUENCE recipe_row_version_seq;

CREATE TABLE recipes (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    title        text,
    description  text,
    minutes      integer NOT NULL DEFAULT 0,
    cuisine      text NOT NULL DEFAULT '',
    protein      text NOT NULL DEFAULT '',
    ingredients  text NOT NULL DEFAULT '',
    allergens    text NOT NULL DEFAULT '',
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

-- The pull query filters household_id then scans row_version > since in order.
CREATE INDEX recipes_hh_rowver ON recipes (household_id, row_version);

-- FORCE so RLS applies even to the table-owning superuser the API connects as.
ALTER TABLE recipes ENABLE ROW LEVEL SECURITY;
ALTER TABLE recipes FORCE  ROW LEVEL SECURITY;

CREATE POLICY recipe_isolation ON recipes
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON recipes TO chalkboard_app;

-- 0002 already grants USAGE/SELECT on ALL SEQUENCES in public; grant explicitly
-- too so this migration stands on its own if the blanket grant is ever narrowed.
GRANT USAGE, SELECT ON SEQUENCE recipe_row_version_seq TO chalkboard_app;
