-- Projects can be completed or archived instead of only deleted.
-- status is 'active' | 'completed' | 'archived'; it rides the existing /v1/projects/sync endpoint.

ALTER TABLE projects ADD COLUMN status text NOT NULL DEFAULT 'active';
