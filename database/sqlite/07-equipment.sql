CREATE TABLE IF NOT EXISTS equipment (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    code TEXT NOT NULL UNIQUE CHECK (length(code) <= 30),
    name TEXT NOT NULL CHECK (length(name) <= 100),
    model TEXT NOT NULL CHECK (length(model) <= 100),
    category_id INTEGER NOT NULL,
    lab_id INTEGER NOT NULL,
    status TEXT NOT NULL DEFAULT 'AVAILABLE' CHECK (length(status) <= 20),
    description TEXT NOT NULL CHECK (length(description) <= 1000),
    image_url TEXT NOT NULL CHECK (length(image_url) <= 255),
    created_at TEXT NOT NULL,
    FOREIGN KEY (category_id) REFERENCES category(id),
    FOREIGN KEY (lab_id) REFERENCES laboratory(id),
    CHECK (status IN ('AVAILABLE','BORROWED','MAINTENANCE'))
);
