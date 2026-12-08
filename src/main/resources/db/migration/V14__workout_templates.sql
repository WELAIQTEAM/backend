CREATE TABLE workout_templates (
    id uuid PRIMARY KEY,
    program_id uuid NOT NULL REFERENCES training_programs(id) ON DELETE CASCADE,
    title varchar(200) NOT NULL,
    exercises jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (program_id, id)
);
ALTER TABLE training_programs ADD COLUMN schedule jsonb NOT NULL DEFAULT '{}';
ALTER TABLE workouts ADD COLUMN template_id uuid,
    ADD FOREIGN KEY (program_id, template_id) REFERENCES workout_templates(program_id, id);
ALTER TABLE planned_exercises ADD COLUMN template_exercise_id uuid;
CREATE INDEX ix_workout_template_history ON workouts(template_id, finished_at DESC, id DESC)
    WHERE finished_at IS NOT NULL AND template_id IS NOT NULL;
