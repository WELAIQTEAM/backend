-- Reject incompatible rows instead of silently dropping sessions or choosing an endpoint of a range.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM workouts WHERE template_id IS NULL OR started_at IS NULL OR skipped_at IS NOT NULL) THEN
        RAISE EXCEPTION 'Resolve workouts without a template or start time before upgrading';
    END IF;
    IF EXISTS (SELECT 1 FROM planned_sets WHERE min_reps IS DISTINCT FROM max_reps) THEN
        RAISE EXCEPTION 'Resolve planned repetition ranges before upgrading';
    END IF;
    IF EXISTS (SELECT 1 FROM training_programs WHERE closed_at IS NOT NULL) THEN
        RAISE EXCEPTION 'Resolve closed programs before upgrading';
    END IF;
END
$$;

ALTER TABLE workouts
    ALTER COLUMN template_id SET NOT NULL,
    ALTER COLUMN started_at SET NOT NULL,
    DROP COLUMN scheduled_date,
    DROP COLUMN skipped_at;
CREATE INDEX ix_workouts_user_started ON workouts(user_id, started_at DESC, id);
CREATE INDEX ix_workouts_program_started ON workouts(program_id, started_at DESC, id);
ALTER TABLE planned_sets DROP COLUMN max_reps;
ALTER TABLE planned_sets RENAME COLUMN min_reps TO reps;
ALTER TABLE training_programs DROP COLUMN closed_at, DROP COLUMN closure_reason;
