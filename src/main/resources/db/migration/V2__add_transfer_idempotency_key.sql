-- The default only fills rows that already exist. New rows must send their own key.
ALTER TABLE transfers ADD COLUMN idempotency_key uuid NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE transfers ALTER COLUMN idempotency_key DROP DEFAULT;

-- Keys are unique per sender, so two users can never collide.
ALTER TABLE transfers ADD CONSTRAINT transfers_from_account_id_idempotency_key_key
    UNIQUE (from_account_id, idempotency_key);
