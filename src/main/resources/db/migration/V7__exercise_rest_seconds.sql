ALTER TABLE planned_exercises ADD COLUMN rest_seconds integer NOT NULL DEFAULT 0 CHECK (rest_seconds >= 0);
