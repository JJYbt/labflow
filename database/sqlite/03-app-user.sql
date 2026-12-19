CREATE TABLE IF NOT EXISTS app_user (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT COLLATE NOCASE NOT NULL UNIQUE CHECK (length(username) <= 40),
    name TEXT NOT NULL CHECK (length(name) <= 50),
    password_hash TEXT NOT NULL CHECK (length(password_hash) <= 100),
    managed_lab_id INTEGER,
    FOREIGN KEY (managed_lab_id) REFERENCES laboratory(id)
);
