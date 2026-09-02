CREATE SEQUENCE meal_plan_row_version_seq;

CREATE TABLE meal_plan_entries (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    household_id    UUID NOT NULL REFERENCES households(id) ON DELETE CASCADE,
    recipe_id       UUID NOT NULL,
    planned_date    DATE NOT NULL,
    meal_type       TEXT NOT NULL CHECK (meal_type IN ('breakfast', 'lunch', 'dinner', 'snack')),
    servings        INT NOT NULL DEFAULT 2,
    updated_ts      BIGINT NOT NULL DEFAULT 0,
    deleted         BOOLEAN NOT NULL DEFAULT false,
    row_version     BIGINT NOT NULL
);

CREATE INDEX meal_plan_entries_hh_rowver ON meal_plan_entries (household_id, row_version);
CREATE INDEX meal_plan_entries_hh_date ON meal_plan_entries (household_id, planned_date);

ALTER TABLE meal_plan_entries ENABLE ROW LEVEL SECURITY;
ALTER TABLE meal_plan_entries FORCE  ROW LEVEL SECURITY;

CREATE POLICY meal_plan_entries_household ON meal_plan_entries
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON meal_plan_entries TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE meal_plan_row_version_seq TO chalkboard_app;
