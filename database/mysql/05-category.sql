USE labflow_modular;

CREATE TABLE IF NOT EXISTS category (
    id BIGINT PRIMARY KEY,
    name VARCHAR(50) NOT NULL
) ENGINE=InnoDB;
