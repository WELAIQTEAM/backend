CREATE TABLE training_programs (
    id uuid PRIMARY KEY,
    user_id varchar(255) NOT NULL REFERENCES users(id),
    title varchar(200) NOT NULL,
    start_date date NOT NULL,
    duration_weeks integer NOT NULL CHECK (duration_weeks > 0),
    activated_at timestamptz,
    closed_at timestamptz,
    closure_reason varchar(32) CHECK (closure_reason IN ('all_workouts_terminal', 'ended_early', 'replaced')),
    CHECK ((closed_at IS NULL) = (closure_reason IS NULL)),
    CHECK (closed_at IS NULL OR activated_at IS NOT NULL),
    UNIQUE (id, user_id)
);
CREATE INDEX ix_programs_user_start ON training_programs(user_id, start_date, id);

CREATE TABLE training_program_phases (
    program_id uuid NOT NULL REFERENCES training_programs(id),
    position integer NOT NULL CHECK (position >= 0),
    title varchar(200) NOT NULL,
    duration_weeks integer NOT NULL CHECK (duration_weeks > 0),
    PRIMARY KEY (program_id, position)
);

CREATE TABLE program_replacements (
    user_id varchar(255) NOT NULL,
    idempotency_key varchar(255) NOT NULL,
    old_program_id uuid NOT NULL UNIQUE,
    new_program_id uuid NOT NULL UNIQUE,
    replaced_at timestamptz NOT NULL,
    PRIMARY KEY (user_id, idempotency_key),
    FOREIGN KEY (old_program_id, user_id) REFERENCES training_programs(id, user_id),
    FOREIGN KEY (new_program_id, user_id) REFERENCES training_programs(id, user_id),
    CHECK (old_program_id <> new_program_id)
);

ALTER TABLE workouts ADD COLUMN program_id uuid, ADD COLUMN skipped_at timestamptz;
UPDATE workouts SET scheduled_date = (started_at AT TIME ZONE 'UTC')::date WHERE scheduled_date IS NULL;

CREATE TEMP TABLE workout_program_windows ON COMMIT DROP AS
WITH anchors AS (
    SELECT id, user_id, scheduled_date, min(scheduled_date) OVER (PARTITION BY user_id) AS anchor
    FROM workouts
)
SELECT id, user_id, anchor + ((scheduled_date - anchor) / 84) * 84 AS start_date FROM anchors;

INSERT INTO training_programs(id, user_id, title, start_date, duration_weeks, activated_at, closed_at, closure_reason)
SELECT gen_random_uuid(), win.user_id, 'Program', win.start_date, 12,
       least(win.start_date::timestamp AT TIME ZONE 'UTC', min(w.started_at)),
       CASE WHEN bool_and(w.finished_at IS NOT NULL) THEN max(w.finished_at) END,
       CASE WHEN bool_and(w.finished_at IS NOT NULL) THEN 'all_workouts_terminal' END
FROM workout_program_windows win JOIN workouts w ON w.id = win.id
GROUP BY win.user_id, win.start_date;

INSERT INTO training_program_phases(program_id, position, title, duration_weeks)
SELECT p.id, phase.position, phase.title, 4 FROM training_programs p
CROSS JOIN (VALUES (0, 'Adaptation'), (1, 'Build'), (2, 'Peak')) phase(position, title);

UPDATE workouts w SET program_id = p.id FROM workout_program_windows win
JOIN training_programs p ON p.user_id = win.user_id AND p.start_date = win.start_date
WHERE win.id = w.id;

ALTER TABLE workouts ALTER COLUMN program_id SET NOT NULL,
    ADD FOREIGN KEY (program_id, user_id) REFERENCES training_programs(id, user_id),
    ADD CHECK (skipped_at IS NULL OR (started_at IS NULL AND finished_at IS NULL));
CREATE INDEX ix_workouts_program_schedule ON workouts(program_id, scheduled_date, id);
