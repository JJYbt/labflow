CREATE TABLE IF NOT EXISTS id_sequence (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    marker TEXT NOT NULL CHECK (length(marker) <= 20)
);
