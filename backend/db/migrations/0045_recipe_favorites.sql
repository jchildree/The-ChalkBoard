-- Hearts on recipes, one row per person per recipe. A users row is per household, so
-- favorites are per person per family. An un-heart is favorite = false, never a delete,
-- so it wins over an older heart still waiting on another device.
-- recipe_id has no foreign key: a heart may arrive before its recipe does.
CREATE TABLE recipe_favorites (
    household_id uuid    NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    user_id      uuid    NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    recipe_id    text    NOT NULL,
    favorite     boolean NOT NULL,
    updated_ts   bigint  NOT NULL,
    PRIMARY KEY (user_id, recipe_id)
);

ALTER TABLE recipe_favorites ENABLE ROW LEVEL SECURITY;
ALTER TABLE recipe_favorites FORCE  ROW LEVEL SECURITY;

CREATE POLICY recipe_favorites_isolation ON recipe_favorites
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON recipe_favorites TO chalkboard_app;
