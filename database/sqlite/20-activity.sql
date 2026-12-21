CREATE TABLE IF NOT EXISTS activity (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    actor_id INTEGER,
    message TEXT NOT NULL CHECK (length(message) <= 300),
    kind TEXT NOT NULL CHECK (length(kind) <= 30),
    created_at TEXT NOT NULL
);
