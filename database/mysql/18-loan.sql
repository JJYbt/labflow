USE labflow_modular;

CREATE TABLE IF NOT EXISTS loan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL UNIQUE,
    device_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    borrowed_at TIMESTAMP NOT NULL,
    due_at TIMESTAMP NOT NULL,
    returned_at TIMESTAMP NULL,
    condition_note VARCHAR(500),
    FOREIGN KEY (device_id) REFERENCES equipment(id),
    FOREIGN KEY (user_id) REFERENCES app_user(id),
    KEY idx_loan_user_due (user_id, returned_at, due_at),
    KEY idx_loan_time (borrowed_at)
) ENGINE=InnoDB;
