CREATE TABLE planned_supersets (
    id UUID PRIMARY KEY,
    workout_id UUID NOT NULL REFERENCES workouts(id) ON DELETE CASCADE,
    CONSTRAINT uq_planned_superset_workout UNIQUE (id, workout_id)
);

ALTER TABLE planned_exercises ADD COLUMN superset_id UUID;
ALTER TABLE planned_exercises ADD CONSTRAINT fk_planned_exercise_superset_same_workout
    FOREIGN KEY (superset_id, workout_id) REFERENCES planned_supersets(id, workout_id);
CREATE INDEX ix_planned_exercises_superset ON planned_exercises(superset_id);
