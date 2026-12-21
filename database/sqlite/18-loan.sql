CREATE TABLE IF NOT EXISTS loan (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    reservation_id INTEGER NOT NULL UNIQUE,
    device_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    borrowed_at TEXT NOT NULL,
    due_at TEXT NOT NULL,
    returned_at TEXT NULL,
    condition_note TEXT CHECK (length(condition_note) <= 500),
    FOREIGN KEY (device_id) REFERENCES equipment(id),
    FOREIGN KEY (user_id) REFERENCES app_user(id)
);
