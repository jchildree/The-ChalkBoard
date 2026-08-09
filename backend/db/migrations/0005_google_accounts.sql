-- M6 B2: per-household Google Calendar connection. One row per connected Google
-- account; the B2 poller (internal/google) reads these to pull calendar events
-- into calendar_events as source='google'. The refresh token is stored encrypted
-- (AES-GCM, key from config) and is never returned to clients.
--
-- last_polled_at is an epoch-millis guard the poller uses to skip accounts polled
-- within the interval, so overlapping ticks do not double-poll.

CREATE TABLE google_accounts (
    id                      uuid PRIMARY KEY,
    household_id            uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    user_id                 uuid REFERENCES users (id) ON DELETE SET NULL,
    encrypted_refresh_token bytea NOT NULL,
    scope                   text NOT NULL DEFAULT '',
    last_polled_at          bigint NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);

-- One Google connection per household; SaveAccount upserts on this key.
CREATE UNIQUE INDEX google_accounts_hh ON google_accounts (household_id);

-- FORCE so RLS applies even to the table-owning superuser the API connects as.
ALTER TABLE google_accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE google_accounts FORCE  ROW LEVEL SECURITY;

CREATE POLICY google_account_isolation ON google_accounts
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON google_accounts TO chalkboard_app;

-- Cross-household server reads for the B2 poll worker. FORCE RLS blocks even the
-- table owner, so the poller cannot enumerate all households from the app role.
-- These SECURITY DEFINER functions run as the superuser owner (BYPASSRLS), the
-- same pattern session_lookup uses to reach across households. The poller never
-- sets app.household_id; it operates as a server process, not a household request.

CREATE FUNCTION google_accounts_list()
RETURNS TABLE (
    id                      uuid,
    household_id            uuid,
    encrypted_refresh_token bytea,
    scope                   text,
    last_polled_at          bigint
)
LANGUAGE sql
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT id, household_id, encrypted_refresh_token, scope, last_polled_at
    FROM google_accounts
$$;

-- Compare-and-set on last_polled_at so two overlapping ticks cannot both claim
-- the same account. Returns the number of rows updated (1 = claimed, 0 = lost).
CREATE FUNCTION google_account_mark_polled(p_id uuid, p_seen bigint, p_now bigint)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    n integer;
BEGIN
    UPDATE google_accounts SET last_polled_at = p_now
    WHERE id = p_id AND last_polled_at = p_seen;
    GET DIAGNOSTICS n = ROW_COUNT;
    RETURN n;
END
$$;

REVOKE ALL ON FUNCTION google_accounts_list()                            FROM PUBLIC;
REVOKE ALL ON FUNCTION google_account_mark_polled(uuid, bigint, bigint)  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION google_accounts_list()                           TO chalkboard_app;
GRANT EXECUTE ON FUNCTION google_account_mark_polled(uuid, bigint, bigint) TO chalkboard_app;
