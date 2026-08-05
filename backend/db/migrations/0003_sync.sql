-- M2 sync slice: the first syncable entity (a grocery item) plus the
-- server-assigned row_version cursor the offline sync engine pulls against.
--
-- Merge model (enforced in Go, see internal/syncengine): every mutable field
-- carries its own *_ts client wall-clock stamp; per-field last-write-wins on
-- those stamps. row_version is a global monotonic cursor bumped only when a row
-- actually changes, so idempotent replays never advance a household's cursor.

-- Global sequence. Monotonic-per-household is satisfied by a single global
-- monotonic sequence; gaps (from other households' writes) are fine because the
-- client only ever compares row_version > its own last-seen cursor.
CREATE SEQUENCE item_row_version_seq;

CREATE TABLE items (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    name         text NOT NULL DEFAULT '',
    name_ts      bigint NOT NULL DEFAULT 0,
    checked      boolean NOT NULL DEFAULT false,
    checked_ts   bigint NOT NULL DEFAULT 0,
    quantity     integer NOT NULL DEFAULT 1,
    quantity_ts  bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    deleted_ts   bigint NOT NULL DEFAULT 0,
    row_version  bigint NOT NULL
);

-- The pull query filters household_id then scans row_version > since in order.
CREATE INDEX items_hh_rowver ON items (household_id, row_version);

-- FORCE so RLS applies even to the table-owning superuser the API connects as.
ALTER TABLE items ENABLE ROW LEVEL SECURITY;
ALTER TABLE items FORCE  ROW LEVEL SECURITY;

CREATE POLICY item_isolation ON items
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON items TO chalkboard_app;

-- 0002 already grants USAGE/SELECT on ALL SEQUENCES in public; grant explicitly
-- too so this migration stands on its own if the blanket grant is ever narrowed.
GRANT USAGE, SELECT ON SEQUENCE item_row_version_seq TO chalkboard_app;
