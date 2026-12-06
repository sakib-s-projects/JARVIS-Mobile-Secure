CREATE TABLE IF NOT EXISTS drive_users (
 google_sub TEXT PRIMARY KEY,
 email TEXT NOT NULL DEFAULT '',
 encrypted_refresh_token TEXT,
 created_at INTEGER NOT NULL,
 updated_at INTEGER,
 last_sync_at INTEGER,
 last_drive_backup_at INTEGER,
 disconnect_cleanup_pending INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS oauth_states (
 state_hash TEXT PRIMARY KEY,
 google_sub TEXT NOT NULL,
 code_verifier TEXT NOT NULL,
 expires_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS oauth_states_expiry ON oauth_states(expires_at);

CREATE TABLE IF NOT EXISTS drive_sessions (
 session_hash TEXT PRIMARY KEY,
 google_sub TEXT NOT NULL,
 created_at INTEGER NOT NULL,
 expires_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS drive_sessions_user ON drive_sessions(google_sub);
CREATE INDEX IF NOT EXISTS drive_sessions_expiry ON drive_sessions(expires_at);
