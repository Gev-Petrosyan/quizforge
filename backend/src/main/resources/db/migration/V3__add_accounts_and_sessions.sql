-- Accounts: every learner signs in with a username and password, and each request carries a bearer token
-- backed by a row in auth_sessions. Profiles stay the owner of all learning data.

ALTER TABLE profiles
    ADD COLUMN username      VARCHAR(30),
    ADD COLUMN password_hash VARCHAR(100);

-- Usernames are stored normalized to lower case, so uniqueness is case-insensitive.
ALTER TABLE profiles
    ADD CONSTRAINT uq_profiles_username UNIQUE (username),
    ADD CONSTRAINT ck_profiles_username_format CHECK (username IS NULL OR username ~ '^[a-z0-9._-]{3,30}$'),
    ADD CONSTRAINT ck_profiles_credentials CHECK ((username IS NULL) = (password_hash IS NULL));

-- The prototype profile seeded in V2 has no credentials, so nobody can sign in as it any more.
-- Its quizzes, attempts and adaptation history are kept untouched.

-- Only a SHA-256 hash of each token is stored: a leaked table does not grant access.
CREATE TABLE auth_sessions
(
    id         BIGSERIAL PRIMARY KEY,
    profile_id BIGINT      NOT NULL CONSTRAINT fk_sessions_profile REFERENCES profiles (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL CONSTRAINT uq_sessions_token_hash UNIQUE,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_sessions_expiry CHECK (expires_at > created_at)
);
CREATE INDEX ix_sessions_profile ON auth_sessions (profile_id);
