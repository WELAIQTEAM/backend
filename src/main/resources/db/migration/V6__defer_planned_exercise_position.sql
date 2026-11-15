ALTER TABLE planned_exercises DROP CONSTRAINT uq_planned_exercise_position;
ALTER TABLE planned_exercises ADD CONSTRAINT uq_planned_exercise_position
    UNIQUE (workout_id, position) DEFERRABLE INITIALLY DEFERRED;
