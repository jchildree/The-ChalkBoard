-- Optional price per unit for a project supply or packing item; NULL means not priced.
ALTER TABLE project_supply_items ADD COLUMN price_cents integer CHECK (price_cents >= 0);
