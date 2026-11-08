-- Receipt-scan usage log. One row per scan attempt; the daily and weekly
-- limits count rows in a rolling 24 hour and 7 day window (see internal/inbox).

CREATE TABLE ocr_usage (
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    used_at      timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX ocr_usage_hh_used ON ocr_usage (household_id, used_at);

ALTER TABLE ocr_usage ENABLE ROW LEVEL SECURITY;
ALTER TABLE ocr_usage FORCE  ROW LEVEL SECURITY;

CREATE POLICY ocr_usage_isolation ON ocr_usage
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, DELETE ON ocr_usage TO chalkboard_app;
