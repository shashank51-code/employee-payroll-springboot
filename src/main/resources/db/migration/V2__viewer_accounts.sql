-- Public signup creates read-only demo accounts, not HR accounts.
CREATE TABLE viewer_accounts (
    username VARCHAR(32) PRIMARY KEY,
    password_hash VARCHAR(60) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
