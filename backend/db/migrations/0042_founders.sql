-- Founders: Plus for life, granted by the server from a founder code, never by Google Play.
ALTER TABLE entitlement ADD COLUMN founder boolean NOT NULL DEFAULT false;
