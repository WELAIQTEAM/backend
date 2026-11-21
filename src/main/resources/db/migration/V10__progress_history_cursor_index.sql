-- Match the complete keyset ordering used by the set-history endpoint.
DROP INDEX ix_progress_sets_history;
CREATE INDEX ix_progress_sets_history ON progress_exercise_sets
    (user_id, exercise_id, workout_started_at DESC, workout_id, exercise_position, set_position, set_id);
