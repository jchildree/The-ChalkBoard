-- M8 health slice: household-scoped health_logs, one daily-aggregate row per
-- (household, user, day). Unlike items/calendar_events this entity does not ride
-- the offline sync engine: writes are whole-row last-write-wins keyed on the
-- client updated_at epoch-millis stamp (NO per-field merge). day is a calendar
-- day string 'YYYY-MM-DD'; a repeated day upserts in place via the unique key.

CREATE TABLE health_logs (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    user_id      uuid NOT NULL,
    day          text NOT NULL,
    steps        integer NOT NULL DEFAULT 0,
    active_kcal  integer NOT NULL DEFAULT 0,
    active_min   integer NOT NULL DEFAULT 0,
    updated_at   bigint NOT NULL DEFAULT 0,
    UNIQUE (household_id, user_id, day)
);

-- The read query filters household_id then scans day >= since in order.
CREATE INDEX health_logs_hh_day ON health_logs (household_id, day);

-- FORCE so RLS applies even to the table-owning superuser the API connects as.
ALTER TABLE health_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE health_logs FORCE  ROW LEVEL SECURITY;

CREATE POLICY health_log_isolation ON health_logs
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON health_logs TO chalkboard_app;
