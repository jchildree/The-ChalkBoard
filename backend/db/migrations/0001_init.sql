-- M1 foundation: households + users with one-household-per-row RLS.
-- Session sets app.household_id; every policy filters on it.

CREATE EXTENSION IF NOT EXISTS citext;

CREATE TABLE households (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name       text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE users (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    email        citext NOT NULL UNIQUE,
    display_name text NOT NULL,
    role         text NOT NULL DEFAULT 'adult' CHECK (role IN ('adult', 'kid')),
    created_at   timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX users_household_id_idx ON users (household_id);

ALTER TABLE households ENABLE ROW LEVEL SECURITY;
ALTER TABLE users ENABLE ROW LEVEL SECURITY;

-- current_setting('app.household_id') has no second arg on purpose: fail-closed,
-- it errors if the GUC is unset rather than leaking across rows.
CREATE POLICY household_isolation ON households
    USING (id = current_setting('app.household_id')::uuid)
    WITH CHECK (id = current_setting('app.household_id')::uuid);

CREATE POLICY user_isolation ON users
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);
