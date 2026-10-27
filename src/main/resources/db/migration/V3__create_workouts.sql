CREATE TABLE workouts (
    id UUID PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    title VARCHAR(200) NOT NULL,
    scheduled_date DATE,
    started_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    notes TEXT,
    CONSTRAINT ck_workout_has_date CHECK (scheduled_date IS NOT NULL OR started_at IS NOT NULL),
    CONSTRAINT ck_workout_finished_range CHECK (finished_at IS NULL OR (started_at IS NOT NULL AND finished_at >= started_at))
);
CREATE INDEX ix_workouts_user_scheduled ON workouts(user_id, scheduled_date, id);

CREATE TABLE planned_exercises (
    id UUID PRIMARY KEY,
    workout_id UUID NOT NULL REFERENCES workouts(id) ON DELETE CASCADE,
    exercise_id UUID NOT NULL REFERENCES exercises(id),
    position INTEGER NOT NULL CHECK (position >= 0),
    notes TEXT,
    CONSTRAINT uq_planned_exercise_position UNIQUE (workout_id, position),
    CONSTRAINT uq_planned_exercise_workout UNIQUE (id, workout_id)
);
CREATE INDEX ix_planned_exercises_exercise ON planned_exercises(exercise_id);

CREATE TABLE planned_sets (
    id UUID PRIMARY KEY,
    planned_exercise_id UUID NOT NULL REFERENCES planned_exercises(id) ON DELETE CASCADE,
    position INTEGER NOT NULL CHECK (position >= 0),
    set_kind VARCHAR(32) NOT NULL CHECK (set_kind IN ('working', 'warmup')),
    min_reps INTEGER CHECK (min_reps >= 0),
    max_reps INTEGER CHECK (max_reps >= 0),
    target_weight_kg NUMERIC(8, 2) CHECK (target_weight_kg >= 0),
    target_duration_sec INTEGER CHECK (target_duration_sec >= 0),
    target_distance_m NUMERIC(10, 2) CHECK (target_distance_m >= 0),
    CONSTRAINT uq_planned_set_position UNIQUE (planned_exercise_id, position),
    CONSTRAINT ck_planned_set_reps_order CHECK (min_reps IS NULL OR max_reps IS NULL OR min_reps <= max_reps)
);

CREATE TABLE exercise_executions (
    id UUID PRIMARY KEY,
    workout_id UUID NOT NULL REFERENCES workouts(id) ON DELETE CASCADE,
    planned_exercise_id UUID UNIQUE REFERENCES planned_exercises(id),
    actual_exercise_id UUID REFERENCES exercises(id),
    outcome VARCHAR(16) NOT NULL CHECK (outcome IN ('pending', 'performed', 'skipped')),
    position INTEGER CHECK (position >= 0),
    notes TEXT,
    CONSTRAINT fk_execution_plan_same_workout FOREIGN KEY (planned_exercise_id, workout_id)
        REFERENCES planned_exercises(id, workout_id),
    CONSTRAINT ck_exercise_execution_fields CHECK (
        (outcome = 'skipped' AND planned_exercise_id IS NOT NULL AND actual_exercise_id IS NULL AND position IS NULL)
        OR (outcome IN ('pending', 'performed') AND actual_exercise_id IS NOT NULL AND position IS NOT NULL)
    )
);
CREATE UNIQUE INDEX uq_exercise_execution_position ON exercise_executions(workout_id, position)
    WHERE outcome IN ('pending', 'performed');
CREATE INDEX ix_exercise_executions_workout ON exercise_executions(workout_id);

CREATE TABLE set_executions (
    id UUID PRIMARY KEY,
    exercise_execution_id UUID NOT NULL REFERENCES exercise_executions(id) ON DELETE CASCADE,
    planned_set_id UUID UNIQUE REFERENCES planned_sets(id),
    outcome VARCHAR(16) NOT NULL CHECK (outcome IN ('performed', 'skipped')),
    position INTEGER CHECK (position >= 0),
    set_kind VARCHAR(32) CHECK (set_kind IN ('working', 'warmup')),
    reps INTEGER CHECK (reps >= 0),
    weight_kg NUMERIC(8, 2) CHECK (weight_kg >= 0),
    duration_sec INTEGER CHECK (duration_sec >= 0),
    distance_m NUMERIC(10, 2) CHECK (distance_m >= 0),
    CONSTRAINT ck_set_execution_fields CHECK (
        (outcome = 'skipped' AND planned_set_id IS NOT NULL AND position IS NULL AND set_kind IS NULL
            AND reps IS NULL AND weight_kg IS NULL AND duration_sec IS NULL AND distance_m IS NULL)
        OR (outcome = 'performed' AND position IS NOT NULL AND set_kind IS NOT NULL
            AND (reps IS NOT NULL OR weight_kg IS NOT NULL OR duration_sec IS NOT NULL OR distance_m IS NOT NULL))
    )
);
CREATE UNIQUE INDEX uq_set_execution_position ON set_executions(exercise_execution_id, position)
    WHERE outcome = 'performed';
CREATE INDEX ix_set_executions_parent ON set_executions(exercise_execution_id);
