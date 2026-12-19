USE labflow_modular;

CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(50) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    managed_lab_id BIGINT,
    FOREIGN KEY (managed_lab_id) REFERENCES laboratory(id)
) ENGINE=InnoDB;
