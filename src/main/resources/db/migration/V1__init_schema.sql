CREATE TABLE users (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username          varchar(50)  NOT NULL UNIQUE,
    hashed_password   varchar(255) NOT NULL,
    full_name         varchar(100) NOT NULL,
    email             varchar(255) NOT NULL UNIQUE,
    role              varchar(20)  NOT NULL DEFAULT 'DEPOSITOR' CHECK (role IN ('DEPOSITOR', 'BANKER')),
    created_at        timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE sessions (
    id                 uuid PRIMARY KEY,
    user_id            bigint       NOT NULL REFERENCES users (id),
    refresh_token_hash varchar(255) NOT NULL UNIQUE,
    user_agent         varchar(500),
    client_ip          varchar(45),
    is_blocked         boolean      NOT NULL DEFAULT false,
    expires_at         timestamptz  NOT NULL,
    created_at         timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX idx_sessions_user_id ON sessions (user_id);

-- Each user has at most one account.
-- balance is a whole number of dong, since VND has no minor unit in use.
CREATE TABLE accounts (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    bigint      NOT NULL UNIQUE REFERENCES users (id),
    balance    bigint      NOT NULL DEFAULT 0 CHECK (balance >= 0),
    currency   varchar(3)  NOT NULL DEFAULT 'VND' CHECK (currency = 'VND'),
    created_at timestamptz NOT NULL DEFAULT now()
);

-- A positive amount is a credit, a negative amount is a debit.
CREATE TABLE entries (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id bigint      NOT NULL REFERENCES accounts (id),
    type       varchar(20) NOT NULL CHECK (type IN ('DEPOSIT', 'TRANSFER')),
    amount     bigint      NOT NULL CHECK (amount <> 0),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_entries_account_id ON entries (account_id);

CREATE TABLE transfers (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_account_id bigint      NOT NULL REFERENCES accounts (id),
    to_account_id   bigint      NOT NULL REFERENCES accounts (id),
    amount          bigint      NOT NULL CHECK (amount > 0),
    created_at      timestamptz NOT NULL DEFAULT now(),
    CHECK (from_account_id <> to_account_id)
);

CREATE INDEX idx_transfers_from_account_id ON transfers (from_account_id);
CREATE INDEX idx_transfers_to_account_id ON transfers (to_account_id);
