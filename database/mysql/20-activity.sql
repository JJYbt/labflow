USE labflow_modular;

CREATE TABLE IF NOT EXISTS activity (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT,
    message VARCHAR(300) NOT NULL,
    kind VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL
) ENGINE=InnoDB;
