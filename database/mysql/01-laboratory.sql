USE labflow_modular;

CREATE TABLE IF NOT EXISTS laboratory (
    id BIGINT PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    location VARCHAR(100) NOT NULL
) ENGINE=InnoDB;
