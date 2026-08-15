ALTER TABLE users   DROP CONSTRAINT IF EXISTS users_role_check;
ALTER TABLE users   ADD  CONSTRAINT users_role_check   CHECK (role IN ('admin', 'adult', 'kid'));
ALTER TABLE invites DROP CONSTRAINT IF EXISTS invites_role_check;
ALTER TABLE invites ADD  CONSTRAINT invites_role_check CHECK (role IN ('admin', 'adult', 'kid'));

CREATE OR REPLACE FUNCTION signup_household(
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
        VALUES (v_household_id, p_email, p_display_name, 'admin', p_password_hash)
        RETURNING id INTO v_user_id;

    household_id := v_household_id;
    user_id      := v_user_id;
    RETURN NEXT;
END
$$;

DROP FUNCTION IF EXISTS session_lookup(text);
CREATE FUNCTION session_lookup(p_token_hash text)
RETURNS TABLE (user_id uuid, household_id uuid, expires_at timestamptz, role text)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    RETURN QUERY
        SELECT s.user_id, s.household_id, s.expires_at, u.role
        FROM sessions s
        JOIN users u ON u.id = s.user_id
        WHERE s.token_hash = p_token_hash;
END
$$;

REVOKE ALL   ON FUNCTION session_lookup(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION session_lookup(text) TO chalkboard_app;
