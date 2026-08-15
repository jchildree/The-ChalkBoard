-- Kid requests slice: one household-scoped table synced through one endpoint
-- with one cursor (see internal/requests). Whole-row last-write-wins on
-- updated_ts, mirroring recipes (0008).

CREATE SEQUENCE request_row_version_seq;

CREATE TABLE kid_requests (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    text         text NOT NULL DEFAULT '',
    requested_by text NOT NULL DEFAULT '',
    status       text NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'approved', 'declined')),
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

CREATE INDEX kid_requests_hh_rowver ON kid_requests (household_id, row_version);

ALTER TABLE kid_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE kid_requests FORCE  ROW LEVEL SECURITY;

CREATE POLICY kid_request_isolation ON kid_requests
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON kid_requests TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE request_row_version_seq TO chalkboard_app;
