-- M6 calendar slice: household-scoped calendar_events, a second syncable entity
-- riding the same offline sync engine as items (see internal/syncengine).
--
-- Merge model (enforced in Go): every mutable field carries its own *_ts client
-- wall-clock stamp; per-field last-write-wins on those stamps. row_version is a
-- global monotonic cursor bumped only when a row actually changes.
--
-- source marks provenance: 'native' rows are fully client-writable; 'google'
-- rows are server-owned (populated by the B2 poller) and the sync engine rejects
-- client writes to them. external_id is the Google row key, nullable for native.

CREATE SEQUENCE calendar_event_row_version_seq;

CREATE TABLE calendar_events (
    id              uuid PRIMARY KEY,
    household_id    uuid NOT NULL REFERENCES households (id) ON DELETE CASCADE,
    source          text NOT NULL DEFAULT 'native',
    external_id     text,
    title           text NOT NULL DEFAULT '',
    title_ts        bigint NOT NULL DEFAULT 0,
    starts_at       bigint NOT NULL DEFAULT 0,
    starts_at_ts    bigint NOT NULL DEFAULT 0,
    ends_at         bigint NOT NULL DEFAULT 0,
    ends_at_ts      bigint NOT NULL DEFAULT 0,
    priority        integer NOT NULL DEFAULT 0,
    priority_ts     bigint NOT NULL DEFAULT 0,
    kind            text NOT NULL DEFAULT 'normal',
    kind_ts         bigint NOT NULL DEFAULT 0,
    is_appointment  boolean NOT NULL DEFAULT false,
    is_appointment_ts bigint NOT NULL DEFAULT 0,
    provider        text NOT NULL DEFAULT '',
    provider_ts     bigint NOT NULL DEFAULT 0,
    driver          text NOT NULL DEFAULT '',
    driver_ts       bigint NOT NULL DEFAULT 0,
    prep_notes      text NOT NULL DEFAULT '',
    prep_notes_ts   bigint NOT NULL DEFAULT 0,
    auto_shifted    boolean NOT NULL DEFAULT false,
    auto_shifted_ts bigint NOT NULL DEFAULT 0,
    deleted         boolean NOT NULL DEFAULT false,
    deleted_ts      bigint NOT NULL DEFAULT 0,
    row_version     bigint NOT NULL
);

-- The pull query filters household_id then scans row_version > since in order.
CREATE INDEX calendar_events_hh_rowver ON calendar_events (household_id, row_version);

-- FORCE so RLS applies even to the table-owning superuser the API connects as.
ALTER TABLE calendar_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE calendar_events FORCE  ROW LEVEL SECURITY;

CREATE POLICY calendar_event_isolation ON calendar_events
    USING (household_id = current_setting('app.household_id')::uuid)
    WITH CHECK (household_id = current_setting('app.household_id')::uuid);

GRANT SELECT, INSERT, UPDATE, DELETE ON calendar_events TO chalkboard_app;

-- 0002 already grants USAGE/SELECT on ALL SEQUENCES in public; grant explicitly
-- too so this migration stands on its own if the blanket grant is ever narrowed.
GRANT USAGE, SELECT ON SEQUENCE calendar_event_row_version_seq TO chalkboard_app;
