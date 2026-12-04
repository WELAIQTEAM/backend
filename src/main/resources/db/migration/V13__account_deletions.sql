CREATE TABLE account_deletions (
    user_id varchar(255) PRIMARY KEY,
    retry_at timestamptz NOT NULL DEFAULT now() + interval '1 minute',
    deleted_at timestamptz
);
CREATE INDEX ix_account_deletions_pending ON account_deletions(retry_at) WHERE deleted_at IS NULL;
