-- Recipes are now sent without a generated cook_source. Moving them past every
-- phone's cursor makes phones fetch them again; updated_ts is left alone.
UPDATE recipes SET row_version = nextval('recipe_row_version_seq') WHERE NOT is_library;
