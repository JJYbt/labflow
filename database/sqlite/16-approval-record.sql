CREATE TABLE IF NOT EXISTS approval_record (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    reservation_id INTEGER NOT NULL,
    actor_id INTEGER NOT NULL,
    decision TEXT NOT NULL CHECK (length(decision) <= 30),
    note TEXT NOT NULL CHECK (length(note) <= 300),
    created_at TEXT NOT NULL,
    FOREIGN KEY (actor_id) REFERENCES app_user(id)
);
