CREATE TABLE IF NOT EXISTS attachment (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    url TEXT NOT NULL CHECK (length(url) <= 255),
    thumbnail_url TEXT NOT NULL CHECK (length(thumbnail_url) <= 255),
    original_name TEXT NOT NULL CHECK (length(original_name) <= 255),
    created_at TEXT NOT NULL,
    FOREIGN KEY (user_id) REFERENCES app_user(id)
);
