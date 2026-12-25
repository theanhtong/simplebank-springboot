-- Users that already exist count as verified, so they can still log in.
ALTER TABLE users ADD COLUMN is_email_verified boolean NOT NULL DEFAULT true;
ALTER TABLE users ALTER COLUMN is_email_verified SET DEFAULT false;

-- Each user has at most one valid link. A new link replaces the old one.
CREATE TABLE email_verifications (
    user_id    bigint PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    token_hash varchar(64)  NOT NULL UNIQUE,
    expires_at timestamptz  NOT NULL
);
