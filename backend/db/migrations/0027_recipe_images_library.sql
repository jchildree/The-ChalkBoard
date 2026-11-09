-- Recipe photos: a remote https URL or a small data:image URI set by the user.
ALTER TABLE recipes ADD COLUMN image_url text NOT NULL DEFAULT '';

-- Library recipes are browsable through the community endpoints but are not
-- pushed to every household's sync feed (there are over a thousand of them).
ALTER TABLE recipes ADD COLUMN is_library boolean NOT NULL DEFAULT false;
CREATE INDEX recipes_library_idx ON recipes (is_library) WHERE is_library;

-- Website photos for community seeds that match imported recipes.
UPDATE recipes SET image_url = 'https://nicholaswilde.io/recipes/assets/images/cream-of-mushroom.webp' WHERE is_community AND household_id IS NULL AND lower(title) = lower('Creamy mushroom soup') AND image_url = '';
UPDATE recipes SET image_url = 'https://nicholaswilde.io/recipes/assets/images/guacamole.jpg' WHERE is_community AND household_id IS NULL AND lower(title) = lower('Guacamole') AND image_url = '';
UPDATE recipes SET image_url = 'https://nicholaswilde.io/recipes/assets/images/mushroom-risotto.webp' WHERE is_community AND household_id IS NULL AND lower(title) = lower('Mushroom Risotto') AND image_url = '';
UPDATE recipes SET image_url = 'https://nicholaswilde.io/recipes/assets/images/shakshuka.webp' WHERE is_community AND household_id IS NULL AND lower(title) = lower('Shakshuka') AND image_url = '';
UPDATE recipes SET image_url = 'https://nicholaswilde.io/recipes/assets/images/veggie-burgers.webp' WHERE is_community AND household_id IS NULL AND lower(title) = lower('Veggie Burger') AND image_url = '';
