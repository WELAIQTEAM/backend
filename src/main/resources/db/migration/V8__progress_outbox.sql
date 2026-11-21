CREATE TABLE outbox_messages (
    id UUID PRIMARY KEY,
    event_type VARCHAR(80) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    workout_id UUID NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    processed_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(500)
);
CREATE INDEX ix_outbox_pending ON outbox_messages (occurred_at, id) WHERE processed_at IS NULL;

CREATE TABLE progress_exercise_workouts (
    user_id VARCHAR(255) NOT NULL,
    workout_id UUID NOT NULL,
    exercise_id UUID NOT NULL,
    workout_started_at TIMESTAMPTZ NOT NULL,
    metric_type VARCHAR(20) NOT NULL,
    metric_value NUMERIC,
    lifted_volume_kg NUMERIC NOT NULL,
    PRIMARY KEY (workout_id, exercise_id)
);
CREATE INDEX ix_progress_workouts_user_time ON progress_exercise_workouts(user_id, workout_started_at, exercise_id);
CREATE INDEX ix_progress_workouts_exercise_time ON progress_exercise_workouts(user_id, exercise_id, workout_started_at, workout_id);

CREATE TABLE progress_exercise_sets (
    set_id UUID PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL,
    workout_id UUID NOT NULL,
    exercise_id UUID NOT NULL,
    workout_title VARCHAR(200) NOT NULL,
    workout_started_at TIMESTAMPTZ NOT NULL,
    exercise_position INTEGER NOT NULL,
    set_position INTEGER NOT NULL,
    set_kind VARCHAR(32) NOT NULL,
    weight_kg NUMERIC,
    reps INTEGER,
    distance_m NUMERIC,
    duration_sec INTEGER,
    set_started_at TIMESTAMPTZ,
    metric_type VARCHAR(20) NOT NULL,
    metric_value NUMERIC
);
CREATE INDEX ix_progress_sets_history ON progress_exercise_sets(user_id, exercise_id, workout_started_at DESC, set_id);
CREATE INDEX ix_progress_sets_record ON progress_exercise_sets(user_id, exercise_id, metric_value DESC, workout_started_at, set_id) WHERE metric_value > 0;

-- Existing completed workouts go through the same idempotent processing path.
INSERT INTO outbox_messages(id, event_type, user_id, workout_id, occurred_at)
SELECT gen_random_uuid(), 'workout.completed', user_id, id, now() FROM workouts WHERE finished_at IS NOT NULL;
