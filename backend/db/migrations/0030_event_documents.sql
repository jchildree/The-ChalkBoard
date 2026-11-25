-- Appointments reference inbox documents by id: a JSON array of uuid strings,
-- whole-field last-write-wins on document_ids_ts like the other calendar fields.

ALTER TABLE calendar_events
    ADD COLUMN document_ids    text   NOT NULL DEFAULT '[]',
    ADD COLUMN document_ids_ts bigint NOT NULL DEFAULT 0;
