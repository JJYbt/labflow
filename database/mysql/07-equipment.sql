USE labflow_modular;

CREATE TABLE IF NOT EXISTS equipment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    model VARCHAR(100) NOT NULL,
    category_id BIGINT NOT NULL,
    lab_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    description VARCHAR(1000) NOT NULL,
    image_url VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    FOREIGN KEY (category_id) REFERENCES category(id),
    FOREIGN KEY (lab_id) REFERENCES laboratory(id),
    CHECK (status IN ('AVAILABLE','BORROWED','MAINTENANCE')),
    KEY idx_equipment_filter (category_id, status, lab_id)
) ENGINE=InnoDB;
