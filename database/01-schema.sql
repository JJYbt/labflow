CREATE TABLE IF NOT EXISTS category (id BIGINT PRIMARY KEY, name VARCHAR(50) NOT NULL);
CREATE TABLE IF NOT EXISTS equipment (id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(30) NOT NULL UNIQUE, name VARCHAR(100) NOT NULL, model VARCHAR(100) NOT NULL, category_id BIGINT NOT NULL, lab_id BIGINT NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE', description VARCHAR(1000) NOT NULL, image_url VARCHAR(255) NOT NULL, created_at TIMESTAMP NOT NULL, FOREIGN KEY(category_id) REFERENCES category(id), FOREIGN KEY(lab_id) REFERENCES laboratory(id), CHECK(status IN ('AVAILABLE','BORROWED','MAINTENANCE')));
CREATE TABLE IF NOT EXISTS tag (id BIGINT PRIMARY KEY, name VARCHAR(40) NOT NULL UNIQUE);
CREATE TABLE IF NOT EXISTS equipment_tag (equipment_id BIGINT NOT NULL, tag_id BIGINT NOT NULL, PRIMARY KEY(equipment_id,tag_id), FOREIGN KEY(equipment_id) REFERENCES equipment(id), FOREIGN KEY(tag_id) REFERENCES tag(id));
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
    FOREIGN KEY(device_id) REFERENCES equipment(id),
    FOREIGN KEY(reporter_id) REFERENCES app_user(id),
    CHECK(status IN ('OPEN','IN_PROGRESS','COMPLETED'))
);

CREATE INDEX idx_maintenance_device
ON maintenance_order(device_id,status);
CREATE TABLE IF NOT EXISTS attachment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    url VARCHAR(255) NOT NULL,
    thumbnail_url VARCHAR(255) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    FOREIGN KEY(user_id) REFERENCES app_user(id)
);
CREATE TABLE IF NOT EXISTS activity (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT,
    message VARCHAR(300) NOT NULL,
    kind VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS report_outbox (
    id VARCHAR(50) PRIMARY KEY,
    payload LONGTEXT NOT NULL,
    delivery_status VARCHAR(20) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_outbox
ON report_outbox(delivery_status,created_at);
