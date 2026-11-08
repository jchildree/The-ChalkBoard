-- Family accounts: every household needs an admin, and kid accounts sign in with a
-- username instead of an email. A kid username is stored in users.email as
-- "<username>@kid.chalkboard" so the existing unique email index keeps usernames unique.

-- Households created before the admin role existed have only adults; promote the
-- earliest member of any household with no admin.
UPDATE users u
SET role = 'admin'
WHERE u.id IN (
    SELECT DISTINCT ON (household_id) id
    FROM users
    WHERE household_id NOT IN (SELECT household_id FROM users WHERE role = 'admin')
    ORDER BY household_id, created_at, id
);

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

    INSERT INTO users (household_id, email, display_name, role, password_hash)
        VALUES (v_invite.household_id, p_email, p_display_name, v_invite.role, p_password_hash)
        RETURNING id INTO v_user_id;

    UPDATE invites SET accepted_at = now() WHERE id = v_invite.id;

    user_id      := v_user_id;
    household_id := v_invite.household_id;
    RETURN NEXT;
END
$$;

REVOKE ALL ON FUNCTION accept_invite(text, citext, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION accept_invite(text, citext, text, text) TO chalkboard_app;
