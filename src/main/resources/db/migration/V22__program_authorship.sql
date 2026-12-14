ALTER TABLE training_programs
    ADD COLUMN created_by text,
    ADD COLUMN created_at timestamptz,
    ADD COLUMN original_prompt text;

-- Existing rows have no reliable creation timestamp.
ALTER TABLE training_programs ALTER COLUMN created_at SET DEFAULT now();

CREATE TABLE program_changes (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id varchar(255) NOT NULL,
    program_id uuid NOT NULL,
    idempotency_key varchar(255) NOT NULL,
    provider text NOT NULL,
    prompt text NOT NULL,
    summary text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    FOREIGN KEY (program_id, user_id) REFERENCES training_programs(id, user_id) ON DELETE CASCADE,
    UNIQUE (user_id, program_id, idempotency_key)
);
CREATE INDEX ix_program_changes_history ON program_changes(program_id, created_at DESC, id DESC);
