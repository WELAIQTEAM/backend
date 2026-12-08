ALTER TABLE workouts ADD COLUMN start_key uuid, ADD COLUMN start_signature text,
    ADD CHECK ((start_key IS NULL) = (start_signature IS NULL));
CREATE UNIQUE INDEX ux_workouts_owner_start_key ON workouts(user_id, start_key) WHERE start_key IS NOT NULL;
