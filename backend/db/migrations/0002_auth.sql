-- M1 auth slice: password hashes, sessions, invites, and the RLS bootstrap.
--
-- Role-bootstrap approach (see Task 1 report):
--   The API connects as the superuser/owner but immediately runs
--   `SET ROLE chalkboard_app` after connecting. chalkboard_app is a NOLOGIN,
--   non-owner role, so it holds no password to wire through env/initdb.
--   Every table below (and in 0001) uses FORCE ROW LEVEL SECURITY so RLS
--   applies even though the tables are owned by the connecting superuser --
--   without FORCE, an owner bypasses RLS entirely.
--   The three pre-auth operations plus session_lookup are SECURITY DEFINER
--   functions owned by the superuser; they run with the owner's privileges
--   and thus bypass RLS internally to reach across households, returning only
--   the minimal rows the caller needs.

-- ---------------------------------------------------------------------------
-- Schema additions
-- ---------------------------------------------------------------------------

-- Intentionally nullable: kid users and pre-acceptance invite rows have no password. The login path MUST reject a NULL hash (no password = cannot log in).
ALTER TABLE users ADD COLUMN password_hash text;

CREATE TABLE sessions (
    token_hash   text PRIMARY KEY,
    user_id      uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    created_at   timestamptz NOT NULL DEFAULT now(),
    expires_at   timestamptz NOT NULL
);

CREATE INDEX sessions_user_id_idx ON sessions (user_id);

CREATE TABLE invites (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    code         text NOT NULL UNIQUE,
    email        citext,
    role         text NOT NULL DEFAULT 'adult' CHECK (role IN ('adult', 'kid')),
    created_at   timestamptz NOT NULL DEFAULT now(),
    expires_at   timestamptz NOT NULL,
    accepted_at  timestamptz
);

CREATE INDEX invites_household_id_idx ON invites (household_id);

-- ---------------------------------------------------------------------------
-- Row-level security
-- ---------------------------------------------------------------------------

-- FORCE so RLS applies even to the table-owning superuser the API connects as.
ALTER TABLE households FORCE ROW LEVEL SECURITY;
ALTER TABLE users      FORCE ROW LEVEL SECURITY;

ALTER TABLE sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE sessions FORCE  ROW LEVEL SECURITY;
ALTER TABLE invites  ENABLE ROW LEVEL SECURITY;
ALTER TABLE invites  FORCE  ROW LEVEL SECURITY;

CREATE POLICY session_isolation ON sessions
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

CREATE POLICY invite_isolation ON invites
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

-- ---------------------------------------------------------------------------
-- Application role (NOLOGIN, non-owner). The API does SET ROLE to this.
-- ---------------------------------------------------------------------------

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'chalkboard_app') THEN
        CREATE ROLE chalkboard_app NOLOGIN;
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO chalkboard_app;

GRANT SELECT, INSERT, UPDATE, DELETE
    ON households, users, sessions, invites
    TO chalkboard_app;

-- Cover any current/future sequences (e.g. serials) in public.
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO chalkboard_app;

-- ---------------------------------------------------------------------------
-- Pre-auth SECURITY DEFINER functions.
-- Owned by the migration/superuser role -> bypass RLS internally.
-- ---------------------------------------------------------------------------

CREATE FUNCTION signup_household(
    p_household_name text,
    p_email          citext,
    p_display_name   text,
    p_password_hash  text
)
RETURNS TABLE (household_id uuid, user_id uuid)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_household_id uuid;
    v_user_id      uuid;
BEGIN
    INSERT INTO households (name)
        VALUES (p_household_name)
        RETURNING id INTO v_household_id;

    INSERT INTO users (household_id, email, display_name, role, password_hash)
        VALUES (v_household_id, p_email, p_display_name, 'adult', p_password_hash)
        RETURNING id INTO v_user_id;

    household_id := v_household_id;
    user_id      := v_user_id;
    RETURN NEXT;
END
$$;

CREATE FUNCTION login_lookup(p_email citext)
RETURNS TABLE (user_id uuid, household_id uuid, password_hash text)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    RETURN QUERY
        SELECT u.id, u.household_id, u.password_hash
        FROM users u
        WHERE u.email = p_email;
END
$$;

CREATE FUNCTION session_lookup(p_token_hash text)
RETURNS TABLE (user_id uuid, household_id uuid, expires_at timestamptz)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    RETURN QUERY
        SELECT s.user_id, s.household_id, s.expires_at
        FROM sessions s
        WHERE s.token_hash = p_token_hash;
END
$$;

CREATE FUNCTION accept_invite(
    p_code          text,
    p_email         citext,
    p_display_name  text,
    p_password_hash text
)
RETURNS TABLE (user_id uuid, household_id uuid)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_invite   invites%ROWTYPE;
    v_user_id  uuid;
BEGIN
    SELECT * INTO v_invite
        FROM invites
        WHERE code = p_code
        FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'invite code invalid' USING ERRCODE = 'check_violation';
    END IF;

    IF v_invite.accepted_at IS NOT NULL THEN
        RAISE EXCEPTION 'invite already used' USING ERRCODE = 'check_violation';
    END IF;

    IF v_invite.expires_at <= now() THEN
        RAISE EXCEPTION 'invite expired' USING ERRCODE = 'check_violation';
    END IF;

    INSERT INTO users (household_id, email, display_name, role, password_hash)
        VALUES (v_invite.household_id, p_email, p_display_name, v_invite.role, p_password_hash)
        RETURNING id INTO v_user_id;

    UPDATE invites SET accepted_at = now() WHERE id = v_invite.id;

    user_id      := v_user_id;
    household_id := v_invite.household_id;
    RETURN NEXT;
END
$$;

-- Lock down function execution to just the app role.
REVOKE ALL ON FUNCTION signup_household(text, citext, text, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION login_lookup(citext)                       FROM PUBLIC;
REVOKE ALL ON FUNCTION session_lookup(text)                       FROM PUBLIC;
REVOKE ALL ON FUNCTION accept_invite(text, citext, text, text)    FROM PUBLIC;

GRANT EXECUTE ON FUNCTION signup_household(text, citext, text, text) TO chalkboard_app;
GRANT EXECUTE ON FUNCTION login_lookup(citext)                       TO chalkboard_app;
GRANT EXECUTE ON FUNCTION session_lookup(text)                       TO chalkboard_app;
GRANT EXECUTE ON FUNCTION accept_invite(text, citext, text, text)    TO chalkboard_app;
