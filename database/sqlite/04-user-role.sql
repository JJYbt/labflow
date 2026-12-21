CREATE TABLE IF NOT EXISTS user_role (
    user_id INTEGER NOT NULL,
    role_code TEXT NOT NULL CHECK (length(role_code) <= 20),
    PRIMARY KEY (user_id, role_code),
    FOREIGN KEY (user_id) REFERENCES app_user(id),
    FOREIGN KEY (role_code) REFERENCES sys_role(code)
);
