-- Seeded recipes carry ids like "seed-beef-tacos" and exist only on devices,
-- so a meal plan entry must be able to reference a non-UUID recipe id.
ALTER TABLE meal_plan_entries ALTER COLUMN recipe_id TYPE TEXT USING recipe_id::text;
