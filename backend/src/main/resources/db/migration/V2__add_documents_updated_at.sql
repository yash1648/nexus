-- documents was omitted from the updated_at columns but the nexus_touch_updated_at()
-- trigger (attached in V1) sets NEW.updated_at on every UPDATE, causing
-- "record "new" has no field "updated_at"" (SQLState 42703). Add the column so
-- the trigger has something to write; existing rows backfill via DEFAULT now().
ALTER TABLE documents ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now();
