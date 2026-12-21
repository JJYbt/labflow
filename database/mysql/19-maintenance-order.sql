USE labflow_modular;

CREATE TABLE IF NOT EXISTS maintenance_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id BIGINT NOT NULL,
    reporter_id BIGINT NOT NULL,
    fault_type VARCHAR(40) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP NULL,
    resolution VARCHAR(1000),
    report_id VARCHAR(50),
    FOREIGN KEY (device_id) REFERENCES equipment(id),
    FOREIGN KEY (reporter_id) REFERENCES app_user(id),
    CHECK (status IN ('OPEN','IN_PROGRESS','COMPLETED')),
    KEY idx_maintenance_device (device_id, status)
) ENGINE=InnoDB;
