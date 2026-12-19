CREATE TABLE IF NOT EXISTS state_audit (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    reservation_id INTEGER NOT NULL,
    old_status TEXT NOT NULL CHECK (length(old_status) <= 30),
    new_status TEXT NOT NULL CHECK (length(new_status) <= 30),
    created_at TEXT NOT NULL
);
