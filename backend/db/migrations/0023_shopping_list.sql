CREATE SEQUENCE shopping_list_row_version_seq;

CREATE TABLE shopping_list_items (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    household_id UUID NOT NULL REFERENCES households(id) ON DELETE CASCADE,
    name         TEXT NOT NULL,
    quantity     TEXT NOT NULL DEFAULT '',
    aisle        TEXT NOT NULL DEFAULT '',
    checked      BOOLEAN NOT NULL DEFAULT false,
    updated_ts   BIGINT NOT NULL DEFAULT 0,
    deleted      BOOLEAN NOT NULL DEFAULT false,
    row_version  BIGINT NOT NULL
);

CREATE INDEX shopping_list_items_hh_rowver ON shopping_list_items (household_id, row_version);

ALTER TABLE shopping_list_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE shopping_list_items FORCE  ROW LEVEL SECURITY;

CREATE POLICY shopping_list_items_household ON shopping_list_items
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON shopping_list_items TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE shopping_list_row_version_seq TO chalkboard_app;
