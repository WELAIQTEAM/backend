CREATE TABLE discarded_workout_starts (
    user_id varchar(255) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    start_key uuid NOT NULL,
    start_signature text NOT NULL,
    PRIMARY KEY (user_id, start_key)
);
