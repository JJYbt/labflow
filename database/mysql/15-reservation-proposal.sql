USE labflow_modular;

CREATE TABLE IF NOT EXISTS reservation_proposal (
    id VARCHAR(36) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    device_id BIGINT NOT NULL,
    start_at TIMESTAMP NOT NULL,
    end_at TIMESTAMP NOT NULL,
    purpose VARCHAR(300) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    reservation_id BIGINT UNIQUE,
    FOREIGN KEY (user_id) REFERENCES app_user(id),
    FOREIGN KEY (device_id) REFERENCES equipment(id),
    CHECK (end_at > start_at)
) ENGINE=InnoDB;
