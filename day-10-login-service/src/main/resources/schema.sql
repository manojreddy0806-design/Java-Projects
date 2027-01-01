CREATE TABLE IF NOT EXISTS accounts (
    id            bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         varchar(120) NOT NULL UNIQUE,
    name          varchar(80)  NOT NULL,
    password_hash varchar(100) NOT NULL,
    role          varchar(10)  NOT NULL CHECK (role IN ('STAFF', 'MANAGER')),
    active        boolean      NOT NULL
);

-- One row for each place somebody is logged in. It only holds a hash of the newest refresh token.
CREATE TABLE IF NOT EXISTS sessions (
    id         uuid                     PRIMARY KEY,
    account_id bigint                   NOT NULL REFERENCES accounts,
    token_hash char(64)                 NOT NULL,
    expires_at timestamp with time zone NOT NULL
);
