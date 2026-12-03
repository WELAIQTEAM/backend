CREATE TABLE agent_activity (
    user_id text NOT NULL,
    client_id text NOT NULL,
    first_seen_at timestamptz NOT NULL,
    last_seen_at timestamptz NOT NULL,
    PRIMARY KEY (user_id, client_id),
    CHECK (first_seen_at <= last_seen_at)
);
