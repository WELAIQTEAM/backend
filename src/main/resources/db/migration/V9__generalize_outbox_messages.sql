-- Preserve existing queued and already processed messages when upgrading from V8.
ALTER TABLE outbox_messages ADD COLUMN payload JSONB;
UPDATE outbox_messages SET payload = jsonb_build_object('user_id', user_id, 'workout_id', workout_id);
ALTER TABLE outbox_messages ALTER COLUMN payload SET NOT NULL;
ALTER TABLE outbox_messages DROP COLUMN user_id;
ALTER TABLE outbox_messages DROP COLUMN workout_id;
