USE labflow_modular;

CREATE TABLE IF NOT EXISTS equipment_report (
    id VARCHAR(36) PRIMARY KEY,
    payload LONGTEXT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CHECK (JSON_VALID(payload))
) ENGINE=InnoDB;
