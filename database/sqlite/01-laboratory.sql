CREATE TABLE IF NOT EXISTS laboratory (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL CHECK (length(name) <= 80),
    location TEXT NOT NULL CHECK (length(location) <= 100)
);
