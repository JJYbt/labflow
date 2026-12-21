USE labflow_modular;

CREATE TABLE IF NOT EXISTS approval_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    decision VARCHAR(30) NOT NULL,
    note VARCHAR(300) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    FOREIGN KEY (actor_id) REFERENCES app_user(id)
) ENGINE=InnoDB;
