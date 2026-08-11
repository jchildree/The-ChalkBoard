-- M10 vacation: projects double as vacations. kind selects the variant
-- ('project' | 'vacation'); start_date/end_date are nullable 'YYYY-MM-DD' text,
-- set only for vacations. They ride the existing /v1/projects/sync endpoint.

ALTER TABLE projects ADD COLUMN kind text NOT NULL DEFAULT 'project';
ALTER TABLE projects ADD COLUMN start_date text;
ALTER TABLE projects ADD COLUMN end_date text;
