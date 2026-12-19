CREATE TABLE IF NOT EXISTS reservation_2 (
    id INTEGER PRIMARY KEY,
    device_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    start_at TEXT NOT NULL,
    end_at TEXT NOT NULL,
    purpose TEXT NOT NULL CHECK (length(purpose) <= 300),
    status TEXT NOT NULL CHECK (length(status) <= 30),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    FOREIGN KEY (device_id) REFERENCES equipment(id),
    FOREIGN KEY (user_id) REFERENCES app_user(id),
    CHECK (end_at>start_at),
    CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED','BORROWED','COMPLETED','RESCHEDULE_REQUIRED')),
    CHECK (id % 4 = 2 AND device_id % 4 = 2)
);
