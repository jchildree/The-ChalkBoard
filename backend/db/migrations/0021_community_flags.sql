ALTER TABLE recipes ADD COLUMN flag_count INT NOT NULL DEFAULT 0;
ALTER TABLE recipes ADD COLUMN community_hidden BOOLEAN NOT NULL DEFAULT false;

CREATE TABLE community_flags (
    recipe_id    UUID NOT NULL REFERENCES recipes(id) ON DELETE CASCADE,
    household_id UUID NOT NULL,
    flagged_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (recipe_id, household_id)
);

DROP POLICY recipe_isolation ON recipes;

CREATE POLICY recipe_isolation ON recipes
    USING (
        (is_community = true AND community_hidden = false)
        OR household_id = current_setting('app.household_id')::uuid
    )
    WITH CHECK (
        household_id = current_setting('app.household_id')::uuid
    );
