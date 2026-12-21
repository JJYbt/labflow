CREATE TABLE IF NOT EXISTS sys_role (
    code TEXT PRIMARY KEY NOT NULL CHECK (length(code) <= 20),
    name TEXT NOT NULL CHECK (length(name) <= 40)
);
