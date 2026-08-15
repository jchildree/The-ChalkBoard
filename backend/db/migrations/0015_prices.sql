-- Price memory: observed grocery prices per item+store, populated from
-- confirmed OCR receipt line-items. Aggregated into "usually $X at Y" microcopy.

CREATE TABLE price_history (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    item         text   NOT NULL DEFAULT '',
    store        text   NOT NULL DEFAULT '',
    price_cents  bigint NOT NULL DEFAULT 0,
    observed_ts  bigint NOT NULL DEFAULT 0
);

CREATE INDEX price_history_hh_item ON price_history (household_id, item, observed_ts);

ALTER TABLE price_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE price_history FORCE  ROW LEVEL SECURITY;

CREATE POLICY price_history_isolation ON price_history
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON price_history TO chalkboard_app;
