-- Inbox documents slice: household-scoped metadata (no file bytes) synced through one
-- endpoint with one cursor (see internal/documents). Whole-row last-write-wins on
-- updated_ts, mirroring kid requests (0011).

CREATE SEQUENCE document_row_version_seq;

CREATE TABLE documents (
    id           uuid PRIMARY KEY,
    household_id uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    kind         text NOT NULL DEFAULT 'document' CHECK (kind IN ('receipt', 'document')),
    status       text NOT NULL DEFAULT 'draft' CHECK (status IN ('draft', 'confirmed')),
    title        text NOT NULL DEFAULT '',
    captured_at  bigint NOT NULL DEFAULT 0,
    updated_ts   bigint NOT NULL DEFAULT 0,
    deleted      boolean NOT NULL DEFAULT false,
    row_version  bigint NOT NULL
);

CREATE INDEX documents_hh_rowver ON documents (household_id, row_version);

ALTER TABLE documents ENABLE ROW LEVEL SECURITY;
ALTER TABLE documents FORCE  ROW LEVEL SECURITY;

CREATE POLICY document_isolation ON documents
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON documents TO chalkboard_app;
GRANT USAGE, SELECT ON SEQUENCE document_row_version_seq TO chalkboard_app;
