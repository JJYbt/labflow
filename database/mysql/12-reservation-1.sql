USE labflow_modular;

CREATE TABLE IF NOT EXISTS reservation_1 (
    id BIGINT PRIMARY KEY,
    device_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    start_at TIMESTAMP NOT NULL,
    end_at TIMESTAMP NOT NULL,
    purpose VARCHAR(300) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    FOREIGN KEY (device_id) REFERENCES equipment(id),
    FOREIGN KEY (user_id) REFERENCES app_user(id),
    CHECK (end_at>start_at),
    CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED','BORROWED','COMPLETED','RESCHEDULE_REQUIRED')),
    KEY idx_res_1_device (device_id, status, start_at, end_at),
    KEY idx_res_1_user (user_id, created_at),
    KEY idx_res_1_status (status, created_at),
    KEY idx_res_1_recent (created_at, id),
    KEY idx_res_1_device_recent (device_id, created_at, id)
) ENGINE=InnoDB;
