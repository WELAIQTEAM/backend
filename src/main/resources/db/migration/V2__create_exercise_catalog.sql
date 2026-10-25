CREATE TABLE exercise_categories
(
    id                 INTEGER PRIMARY KEY CHECK (id > 0),
    parent_category_id INTEGER REFERENCES exercise_categories (id),
    name               VARCHAR(200) NOT NULL,
    CHECK (parent_category_id IS NULL OR parent_category_id <> id)
);
CREATE INDEX ix_exercise_categories_parent ON exercise_categories (parent_category_id);
CREATE TABLE muscles
(
    id               INTEGER PRIMARY KEY CHECK (id > 0),
    parent_muscle_id INTEGER REFERENCES muscles (id),
    name             VARCHAR(200) NOT NULL,
    CHECK (parent_muscle_id IS NULL OR parent_muscle_id <> id)
);
CREATE INDEX ix_muscles_parent ON muscles (parent_muscle_id);
CREATE TABLE exercises
(
    id               UUID PRIMARY KEY,
    source_id        INTEGER UNIQUE CHECK (source_id > 0),
    category_id      INTEGER      NOT NULL REFERENCES exercise_categories (id),
    name             VARCHAR(300) NOT NULL,
    measurement_type VARCHAR(32)  NOT NULL CHECK (measurement_type IN
                                                  ('reps', 'reps_weight', 'duration', 'distance_duration')),
    description      TEXT,
    warning          TEXT,
    instruction_text TEXT,
    img_url          TEXT,
    video_url        TEXT
);
CREATE INDEX ix_exercises_category ON exercises (category_id);
CREATE TABLE exercise_muscles
(
    exercise_id        UUID          NOT NULL REFERENCES exercises (id),
    muscle_id          INTEGER       NOT NULL REFERENCES muscles (id),
    profile_kind       VARCHAR(16)   NOT NULL CHECK (profile_kind IN ('overview', 'detail')),
    display_percentage NUMERIC(5, 2) NOT NULL CHECK (display_percentage BETWEEN 0 AND 100),
    PRIMARY KEY (exercise_id, muscle_id, profile_kind)
);
CREATE INDEX ix_exercise_muscles_muscle ON exercise_muscles (muscle_id);
CREATE TABLE exercise_alternatives
(
    exercise_id             UUID    NOT NULL REFERENCES exercises (id),
    alternative_exercise_id UUID    NOT NULL REFERENCES exercises (id),
    position                INTEGER NOT NULL CHECK (position >= 0),
    PRIMARY KEY (exercise_id, alternative_exercise_id),
    UNIQUE (exercise_id, position),
    CHECK (exercise_id <> alternative_exercise_id)
);
CREATE INDEX ix_exercise_alternatives_target ON exercise_alternatives (alternative_exercise_id);
