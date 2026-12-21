CREATE TABLE IF NOT EXISTS reservation_proposal (
    id TEXT PRIMARY KEY NOT NULL CHECK (length(id) <= 36),
    user_id INTEGER NOT NULL,
    device_id INTEGER NOT NULL,
    start_at TEXT NOT NULL,
    end_at TEXT NOT NULL,
    purpose TEXT NOT NULL CHECK (length(purpose) <= 300),
    expires_at TEXT NOT NULL,
    reservation_id INTEGER UNIQUE,
    FOREIGN KEY (user_id) REFERENCES app_user(id),
    FOREIGN KEY (device_id) REFERENCES equipment(id),
    CHECK (end_at > start_at)
);
