ALTER TABLE training_program_phases
    DROP CONSTRAINT training_program_phases_program_id_fkey,
    ADD FOREIGN KEY (program_id) REFERENCES training_programs(id) ON DELETE CASCADE;

ALTER TABLE workouts
    DROP CONSTRAINT workouts_program_id_user_id_fkey,
    ADD FOREIGN KEY (program_id, user_id) REFERENCES training_programs(id, user_id) ON DELETE CASCADE;

ALTER TABLE program_replacements
    DROP CONSTRAINT program_replacements_old_program_id_user_id_fkey,
    DROP CONSTRAINT program_replacements_new_program_id_user_id_fkey,
    ADD FOREIGN KEY (old_program_id, user_id) REFERENCES training_programs(id, user_id) ON DELETE CASCADE,
    ADD FOREIGN KEY (new_program_id, user_id) REFERENCES training_programs(id, user_id) ON DELETE CASCADE;

-- Older installations could delete workouts independently of the projections or outbox.
-- Enforce new writes and cascade all matching rows without discarding historical orphans.
ALTER TABLE progress_exercise_workouts
    ADD FOREIGN KEY (workout_id) REFERENCES workouts(id) ON DELETE CASCADE NOT VALID;
ALTER TABLE progress_exercise_sets
    ADD FOREIGN KEY (workout_id) REFERENCES workouts(id) ON DELETE CASCADE NOT VALID;
CREATE INDEX ix_progress_sets_workout ON progress_exercise_sets(workout_id);

ALTER TABLE outbox_messages ADD COLUMN workout_id uuid GENERATED ALWAYS AS (
    CASE WHEN event_type IN ('workout.completed', 'workout.results_changed')
         THEN (payload ->> 'workout_id')::uuid END
) STORED;
ALTER TABLE outbox_messages
    ADD FOREIGN KEY (workout_id) REFERENCES workouts(id) ON DELETE CASCADE NOT VALID;
CREATE INDEX ix_outbox_workout ON outbox_messages(workout_id) WHERE workout_id IS NOT NULL;

-- A discarded start outlives its workout. Legacy signatures begin with the template UUID.
ALTER TABLE discarded_workout_starts ADD COLUMN program_id uuid;
UPDATE discarded_workout_starts d SET program_id = p.id
FROM workout_templates t JOIN training_programs p ON p.id = t.program_id
WHERE split_part(d.start_signature, '|', 1) = t.id::text AND p.user_id = d.user_id;
ALTER TABLE discarded_workout_starts
    ADD FOREIGN KEY (program_id, user_id) REFERENCES training_programs(id, user_id) ON DELETE CASCADE;
CREATE INDEX ix_discarded_starts_program ON discarded_workout_starts(program_id);
