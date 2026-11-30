-- A chore is a task with weekdays set. days: bit 0 = Monday ... bit 6 = Sunday.
-- done_days: comma-separated ISO dates the chore was ticked.
ALTER TABLE tasks
    ADD COLUMN assignee_id   text    NOT NULL DEFAULT '',
    ADD COLUMN assignee_name text    NOT NULL DEFAULT '',
    ADD COLUMN days          integer NOT NULL DEFAULT 0,
    ADD COLUMN done_days     text    NOT NULL DEFAULT '';
