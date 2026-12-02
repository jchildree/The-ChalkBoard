-- Hide starter recipes that were not good enough to ship (thin ingredient lists,
-- no cook time). Soft-delete so phones drop them on the next sync; a household's
-- own copy of a recipe is left alone.
UPDATE recipes
SET deleted = true, row_version = nextval('recipe_row_version_seq')
WHERE is_community AND NOT is_library AND household_id IS NULL AND NOT deleted
  AND title IN (
    'Steak salad',
    'Spaghetti carbonara',
    'Prawn and avocado salad',
    'Pasta with prawn and courgette',
    'Light chicken soup with buckwheat noodles',
    'Greek salad',
    'Fish chowder soup',
    'Fireside Special',
    'Chicken broth',
    'Beer Bread'
  );
