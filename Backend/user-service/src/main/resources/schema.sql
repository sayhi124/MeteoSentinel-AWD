CREATE TABLE IF NOT EXISTS event_outbox (
    id VARCHAR(36) PRIMARY KEY,
    body TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS profiles (
    subject_id VARCHAR(255) PRIMARY KEY,
    locale VARCHAR(16) NOT NULL,
    units VARCHAR(16) NOT NULL,
    favorite_city VARCHAR(64) NOT NULL
);

CREATE TABLE IF NOT EXISTS context_messages (context_key VARCHAR(150) PRIMARY KEY, body TEXT NOT NULL, changed_ms BIGINT NOT NULL);
