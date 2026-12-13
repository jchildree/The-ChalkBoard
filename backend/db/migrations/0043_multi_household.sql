-- One person in several households. A person is one users row per household; rows are the
-- same person when they share an email and a password hash. Everything keyed on users.id and
-- household_id (RLS, sessions, assignments) keeps working unchanged.

ALTER TABLE users DROP CONSTRAINT IF EXISTS users_email_key;
CREATE UNIQUE INDEX users_household_email_idx ON users (household_id, email);

-- Signing up or accepting a brand new invite still refuses an email that already has an
-- account anywhere; that person joins with join_household instead.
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
    IF EXISTS (SELECT 1 FROM users u WHERE u.email = p_email) THEN
        RAISE EXCEPTION 'email already registered' USING ERRCODE = 'unique_violation';
    END IF;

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

CREATE OR REPLACE FUNCTION accept_invite(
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

    IF v_invite.role <> 'kid' AND p_email::text LIKE '%@kid.chalkboard' THEN
        RAISE EXCEPTION 'adults sign in with an email' USING ERRCODE = 'check_violation';
    END IF;

    IF EXISTS (SELECT 1 FROM users u WHERE u.email = p_email) THEN
        RAISE EXCEPTION 'email already registered' USING ERRCODE = 'unique_violation';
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

-- Most recently used household first, so a login lands where the person left off.
CREATE OR REPLACE FUNCTION login_lookup(p_email citext)
RETURNS TABLE (user_id uuid, household_id uuid, password_hash text)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    RETURN QUERY
        SELECT u.id, u.household_id, u.password_hash
        FROM users u
        WHERE u.email = p_email
        ORDER BY (SELECT max(s.created_at) FROM sessions s WHERE s.user_id = u.id) DESC NULLS LAST,
                 u.created_at, u.id;
END
$$;

-- Every household this person belongs to (including the current one).
CREATE FUNCTION my_households(p_user_id uuid)
RETURNS TABLE (household_id uuid, household_name text, user_id uuid, role text)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    RETURN QUERY
        SELECT o.household_id, h.name, o.id, o.role
        FROM users me
        JOIN users o ON o.email = me.email AND o.password_hash = me.password_hash
        JOIN households h ON h.id = o.household_id
        WHERE me.id = p_user_id AND me.password_hash IS NOT NULL
        ORDER BY h.name, o.household_id;
END
$$;

-- An existing signed-in person accepts an invite into another household. The new row copies
-- their email, name and password hash, which is what links the rows as one person.
CREATE FUNCTION join_household(p_user_id uuid, p_code text)
RETURNS TABLE (user_id uuid, household_id uuid)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_invite  invites%ROWTYPE;
    v_me      users%ROWTYPE;
    v_user_id uuid;
BEGIN
    SELECT * INTO v_me FROM users WHERE id = p_user_id;
    IF NOT FOUND OR v_me.password_hash IS NULL OR v_me.email::text LIKE '%@kid.chalkboard' THEN
        RAISE EXCEPTION 'account cannot join another family' USING ERRCODE = 'check_violation';
    END IF;

    SELECT * INTO v_invite FROM invites WHERE code = p_code FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'invite code invalid' USING ERRCODE = 'check_violation';
    END IF;
    IF v_invite.accepted_at IS NOT NULL THEN
        RAISE EXCEPTION 'invite already used' USING ERRCODE = 'check_violation';
    END IF;
    IF v_invite.expires_at <= now() THEN
        RAISE EXCEPTION 'invite expired' USING ERRCODE = 'check_violation';
    END IF;
    IF v_invite.role = 'kid' THEN
        RAISE EXCEPTION 'kid invites are for new kid accounts' USING ERRCODE = 'check_violation';
    END IF;
    IF EXISTS (SELECT 1 FROM users u WHERE u.household_id = v_invite.household_id AND u.email = v_me.email) THEN
        RAISE EXCEPTION 'already a member' USING ERRCODE = 'unique_violation';
    END IF;

    INSERT INTO users (household_id, email, display_name, role, password_hash)
        VALUES (v_invite.household_id, v_me.email, v_me.display_name, v_invite.role, v_me.password_hash)
        RETURNING id INTO v_user_id;

    UPDATE invites SET accepted_at = now() WHERE id = v_invite.id;

    user_id      := v_user_id;
    household_id := v_invite.household_id;
    RETURN NEXT;
END
$$;

-- Password reset proves ownership of the email, so it covers every household's row.
CREATE FUNCTION set_password_by_email(p_email citext, p_hash text)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_count integer;
BEGIN
    UPDATE users SET password_hash = p_hash WHERE email = p_email;
    GET DIAGNOSTICS v_count = ROW_COUNT;
    DELETE FROM sessions WHERE user_id IN (SELECT id FROM users WHERE email = p_email);
    RETURN v_count;
END
$$;

REVOKE ALL ON FUNCTION signup_household(text, citext, text, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION accept_invite(text, citext, text, text)    FROM PUBLIC;
REVOKE ALL ON FUNCTION login_lookup(citext)                       FROM PUBLIC;
REVOKE ALL ON FUNCTION my_households(uuid)                        FROM PUBLIC;
REVOKE ALL ON FUNCTION join_household(uuid, text)                 FROM PUBLIC;
REVOKE ALL ON FUNCTION set_password_by_email(citext, text)        FROM PUBLIC;
GRANT EXECUTE ON FUNCTION signup_household(text, citext, text, text) TO chalkboard_app;
GRANT EXECUTE ON FUNCTION accept_invite(text, citext, text, text)    TO chalkboard_app;
GRANT EXECUTE ON FUNCTION login_lookup(citext)                       TO chalkboard_app;
GRANT EXECUTE ON FUNCTION my_households(uuid)                        TO chalkboard_app;
GRANT EXECUTE ON FUNCTION join_household(uuid, text)                 TO chalkboard_app;
GRANT EXECUTE ON FUNCTION set_password_by_email(citext, text)        TO chalkboard_app;
