ALTER TABLE set_executions
    ADD COLUMN started_at TIMESTAMPTZ,
    ADD COLUMN finished_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_set_execution_time_order CHECK (finished_at >= started_at);
