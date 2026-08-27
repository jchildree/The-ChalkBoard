-- Add ordered cooking steps to recipes. Like ingredients/allergens, steps is
-- newline-joined text (the client joins/splits).

ALTER TABLE recipes ADD COLUMN steps text NOT NULL DEFAULT '';
