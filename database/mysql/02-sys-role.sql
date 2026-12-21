USE labflow_modular;

CREATE TABLE IF NOT EXISTS sys_role (
    code VARCHAR(20) PRIMARY KEY,
    name VARCHAR(40) NOT NULL
) ENGINE=InnoDB;
