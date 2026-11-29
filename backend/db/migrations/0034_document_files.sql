-- Documents gain a description and attachments. "files" is a JSON array of
-- {id,name,mime,size}, part of the row's last-write-wins sync. The bytes live in
-- document_files so the existing pg_dump backup covers them.

ALTER TABLE documents
    ADD COLUMN description text NOT NULL DEFAULT '',
    ADD COLUMN files       text NOT NULL DEFAULT '[]';

CREATE TABLE document_files (
    household_id uuid  NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    id           uuid  NOT NULL,
    data         bytea NOT NULL,
    PRIMARY KEY (household_id, id)
);

ALTER TABLE document_files ENABLE ROW LEVEL SECURITY;
ALTER TABLE document_files FORCE  ROW LEVEL SECURITY;

CREATE POLICY document_file_isolation ON document_files
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON document_files TO chalkboard_app;
