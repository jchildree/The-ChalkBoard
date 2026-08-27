-- cook_source holds canonical Cooklang markup and is the authoritative recipe
-- source. Legacy rows land here empty; the Go pass (recipes.BackfillCookSource
-- and applyRecipeMutations) synthesizes markup from ingredients/steps so the
-- lossy synthesis logic lives with the parser rather than in SQL.

ALTER TABLE recipes ADD COLUMN cook_source text NOT NULL DEFAULT '';
