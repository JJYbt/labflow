USE labflow_modular;

CREATE TABLE IF NOT EXISTS state_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    old_status VARCHAR(30) NOT NULL,
    new_status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL
) ENGINE=InnoDB;
