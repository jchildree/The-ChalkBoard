-- An invite code adds any number of people until it expires or an admin revokes it, and may be
-- typed in either case. Nothing sets accepted_at any more; codes used up before this stay dead.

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
        WHERE code = upper(p_code)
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

    user_id      := v_user_id;
    household_id := v_invite.household_id;
    RETURN NEXT;
END
$$;

CREATE OR REPLACE FUNCTION join_household(p_user_id uuid, p_code text)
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

    SELECT * INTO v_invite FROM invites WHERE code = upper(p_code) FOR UPDATE;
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

    user_id      := v_user_id;
    household_id := v_invite.household_id;
    RETURN NEXT;
END
$$;
