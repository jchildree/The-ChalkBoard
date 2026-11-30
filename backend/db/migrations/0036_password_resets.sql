-- One pending emailed reset code per user. attempts counts wrong guesses since window_start and
-- survives a new code, so asking for another code does not buy more guesses.
CREATE TABLE password_resets (
    user_id      uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    code_hash    text NOT NULL,
    sent_at      timestamptz NOT NULL,
    window_start timestamptz NOT NULL,
    attempts     integer NOT NULL DEFAULT 0
);

ALTER TABLE password_resets ENABLE ROW LEVEL SECURITY;
ALTER TABLE password_resets FORCE  ROW LEVEL SECURITY;

CREATE POLICY password_reset_isolation ON password_resets
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON password_resets TO chalkboard_app;
