CREATE TABLE IF NOT EXISTS maintenance_order (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    device_id INTEGER NOT NULL,
    reporter_id INTEGER NOT NULL,
    fault_type TEXT NOT NULL CHECK (length(fault_type) <= 40),
    description TEXT NOT NULL CHECK (length(description) <= 1000),
    status TEXT NOT NULL CHECK (length(status) <= 30),
    created_at TEXT NOT NULL,
    completed_at TEXT NULL,
    resolution TEXT CHECK (length(resolution) <= 1000),
    report_id TEXT CHECK (length(report_id) <= 50),
    FOREIGN KEY (device_id) REFERENCES equipment(id),
    FOREIGN KEY (reporter_id) REFERENCES app_user(id),
    CHECK (status IN ('OPEN','IN_PROGRESS','COMPLETED'))
);
