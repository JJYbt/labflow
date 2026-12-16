-- H2 schema for local development and integration tests.
CREATE TABLE IF NOT EXISTS laboratory (id BIGINT PRIMARY KEY, name VARCHAR(80) NOT NULL, location VARCHAR(100) NOT NULL);
CREATE TABLE IF NOT EXISTS sys_role (code VARCHAR(20) PRIMARY KEY, name VARCHAR(40) NOT NULL);
CREATE TABLE IF NOT EXISTS app_user (id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(40) NOT NULL UNIQUE, name VARCHAR(50) NOT NULL, password_hash VARCHAR(100) NOT NULL, managed_lab_id BIGINT, FOREIGN KEY(managed_lab_id) REFERENCES laboratory(id));
CREATE TABLE IF NOT EXISTS user_role (user_id BIGINT NOT NULL, role_code VARCHAR(20) NOT NULL, PRIMARY KEY(user_id,role_code), FOREIGN KEY(user_id) REFERENCES app_user(id), FOREIGN KEY(role_code) REFERENCES sys_role(code));
CREATE TABLE IF NOT EXISTS category (id BIGINT PRIMARY KEY, name VARCHAR(50) NOT NULL);
CREATE TABLE IF NOT EXISTS equipment (id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(30) NOT NULL UNIQUE, name VARCHAR(100) NOT NULL, model VARCHAR(100) NOT NULL, category_id BIGINT NOT NULL, lab_id BIGINT NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE', description VARCHAR(1000) NOT NULL, image_url VARCHAR(255) NOT NULL, created_at TIMESTAMP NOT NULL, FOREIGN KEY(category_id) REFERENCES category(id), FOREIGN KEY(lab_id) REFERENCES laboratory(id), CHECK(status IN ('AVAILABLE','BORROWED','MAINTENANCE')));
CREATE TABLE IF NOT EXISTS tag (id BIGINT PRIMARY KEY, name VARCHAR(40) NOT NULL UNIQUE);
CREATE TABLE IF NOT EXISTS equipment_tag (equipment_id BIGINT NOT NULL, tag_id BIGINT NOT NULL, PRIMARY KEY(equipment_id,tag_id), FOREIGN KEY(equipment_id) REFERENCES equipment(id), FOREIGN KEY(tag_id) REFERENCES tag(id));
CREATE TABLE IF NOT EXISTS attachment (id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, url VARCHAR(255) NOT NULL, thumbnail_url VARCHAR(255) NOT NULL, original_name VARCHAR(255) NOT NULL, created_at TIMESTAMP NOT NULL, FOREIGN KEY(user_id) REFERENCES app_user(id));
CREATE TABLE IF NOT EXISTS id_sequence (id BIGINT AUTO_INCREMENT PRIMARY KEY, marker VARCHAR(20) NOT NULL);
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
);
CREATE TABLE IF NOT EXISTS reservation_0 (id BIGINT PRIMARY KEY, device_id BIGINT NOT NULL, user_id BIGINT NOT NULL, start_at TIMESTAMP NOT NULL, end_at TIMESTAMP NOT NULL, purpose VARCHAR(300) NOT NULL, status VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL, FOREIGN KEY(device_id) REFERENCES equipment(id), FOREIGN KEY(user_id) REFERENCES app_user(id), CHECK(end_at>start_at), CHECK(status IN ('PENDING','APPROVED','REJECTED','CANCELLED','BORROWED','COMPLETED','RESCHEDULE_REQUIRED')));
CREATE TABLE IF NOT EXISTS reservation_1 (id BIGINT PRIMARY KEY, device_id BIGINT NOT NULL, user_id BIGINT NOT NULL, start_at TIMESTAMP NOT NULL, end_at TIMESTAMP NOT NULL, purpose VARCHAR(300) NOT NULL, status VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL, FOREIGN KEY(device_id) REFERENCES equipment(id), FOREIGN KEY(user_id) REFERENCES app_user(id), CHECK(end_at>start_at), CHECK(status IN ('PENDING','APPROVED','REJECTED','CANCELLED','BORROWED','COMPLETED','RESCHEDULE_REQUIRED')));
CREATE TABLE IF NOT EXISTS reservation_2 (id BIGINT PRIMARY KEY, device_id BIGINT NOT NULL, user_id BIGINT NOT NULL, start_at TIMESTAMP NOT NULL, end_at TIMESTAMP NOT NULL, purpose VARCHAR(300) NOT NULL, status VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL, FOREIGN KEY(device_id) REFERENCES equipment(id), FOREIGN KEY(user_id) REFERENCES app_user(id), CHECK(end_at>start_at), CHECK(status IN ('PENDING','APPROVED','REJECTED','CANCELLED','BORROWED','COMPLETED','RESCHEDULE_REQUIRED')));
CREATE TABLE IF NOT EXISTS reservation_3 (id BIGINT PRIMARY KEY, device_id BIGINT NOT NULL, user_id BIGINT NOT NULL, start_at TIMESTAMP NOT NULL, end_at TIMESTAMP NOT NULL, purpose VARCHAR(300) NOT NULL, status VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL, FOREIGN KEY(device_id) REFERENCES equipment(id), FOREIGN KEY(user_id) REFERENCES app_user(id), CHECK(end_at>start_at), CHECK(status IN ('PENDING','APPROVED','REJECTED','CANCELLED','BORROWED','COMPLETED','RESCHEDULE_REQUIRED')));
CREATE OR REPLACE VIEW reservation_all AS SELECT * FROM reservation_0 UNION ALL SELECT * FROM reservation_1 UNION ALL SELECT * FROM reservation_2 UNION ALL SELECT * FROM reservation_3;
CREATE TABLE IF NOT EXISTS approval_record (id BIGINT AUTO_INCREMENT PRIMARY KEY, reservation_id BIGINT NOT NULL, actor_id BIGINT NOT NULL, decision VARCHAR(30) NOT NULL, note VARCHAR(300) NOT NULL, created_at TIMESTAMP NOT NULL, FOREIGN KEY(actor_id) REFERENCES app_user(id));
CREATE TABLE IF NOT EXISTS loan (id BIGINT AUTO_INCREMENT PRIMARY KEY, reservation_id BIGINT NOT NULL UNIQUE, device_id BIGINT NOT NULL, user_id BIGINT NOT NULL, borrowed_at TIMESTAMP NOT NULL, due_at TIMESTAMP NOT NULL, returned_at TIMESTAMP NULL, condition_note VARCHAR(500), FOREIGN KEY(device_id) REFERENCES equipment(id), FOREIGN KEY(user_id) REFERENCES app_user(id));
CREATE TABLE IF NOT EXISTS maintenance_order (id BIGINT AUTO_INCREMENT PRIMARY KEY, device_id BIGINT NOT NULL, reporter_id BIGINT NOT NULL, fault_type VARCHAR(40) NOT NULL, description VARCHAR(1000) NOT NULL, status VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL, completed_at TIMESTAMP NULL, resolution VARCHAR(1000), report_id VARCHAR(50), FOREIGN KEY(device_id) REFERENCES equipment(id), FOREIGN KEY(reporter_id) REFERENCES app_user(id), CHECK(status IN ('OPEN','IN_PROGRESS','COMPLETED')));
CREATE TABLE IF NOT EXISTS activity (id BIGINT AUTO_INCREMENT PRIMARY KEY, actor_id BIGINT, message VARCHAR(300) NOT NULL, kind VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL);
CREATE TABLE IF NOT EXISTS state_audit (id BIGINT AUTO_INCREMENT PRIMARY KEY, reservation_id BIGINT NOT NULL, old_status VARCHAR(30) NOT NULL, new_status VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL);
CREATE TABLE IF NOT EXISTS report_outbox (id VARCHAR(50) PRIMARY KEY, payload LONGTEXT NOT NULL, delivery_status VARCHAR(20) NOT NULL, attempts INT NOT NULL DEFAULT 0, created_at TIMESTAMP NOT NULL);
CREATE INDEX IF NOT EXISTS idx_equipment_filter ON equipment(category_id,status,lab_id);
CREATE INDEX IF NOT EXISTS idx_loan_user_due ON loan(user_id,returned_at,due_at);
CREATE INDEX IF NOT EXISTS idx_loan_time ON loan(borrowed_at);
CREATE INDEX IF NOT EXISTS idx_maintenance_device ON maintenance_order(device_id,status);
CREATE INDEX IF NOT EXISTS idx_outbox ON report_outbox(delivery_status,created_at);
CREATE INDEX IF NOT EXISTS idx_res_0_device ON reservation_0(device_id,status,start_at,end_at);
CREATE INDEX IF NOT EXISTS idx_res_0_user ON reservation_0(user_id,created_at);
CREATE INDEX IF NOT EXISTS idx_res_0_status ON reservation_0(status,created_at);
CREATE INDEX IF NOT EXISTS idx_res_0_recent ON reservation_0(created_at,id);
CREATE INDEX IF NOT EXISTS idx_res_0_device_recent ON reservation_0(device_id,created_at,id);
CREATE INDEX IF NOT EXISTS idx_res_1_device ON reservation_1(device_id,status,start_at,end_at);
CREATE INDEX IF NOT EXISTS idx_res_1_user ON reservation_1(user_id,created_at);
CREATE INDEX IF NOT EXISTS idx_res_1_status ON reservation_1(status,created_at);
CREATE INDEX IF NOT EXISTS idx_res_1_recent ON reservation_1(created_at,id);
CREATE INDEX IF NOT EXISTS idx_res_1_device_recent ON reservation_1(device_id,created_at,id);
CREATE INDEX IF NOT EXISTS idx_res_2_device ON reservation_2(device_id,status,start_at,end_at);
CREATE INDEX IF NOT EXISTS idx_res_2_user ON reservation_2(user_id,created_at);
CREATE INDEX IF NOT EXISTS idx_res_2_status ON reservation_2(status,created_at);
CREATE INDEX IF NOT EXISTS idx_res_2_recent ON reservation_2(created_at,id);
CREATE INDEX IF NOT EXISTS idx_res_2_device_recent ON reservation_2(device_id,created_at,id);
CREATE INDEX IF NOT EXISTS idx_res_3_device ON reservation_3(device_id,status,start_at,end_at);
CREATE INDEX IF NOT EXISTS idx_res_3_user ON reservation_3(user_id,created_at);
CREATE INDEX IF NOT EXISTS idx_res_3_status ON reservation_3(status,created_at);
CREATE INDEX IF NOT EXISTS idx_res_3_recent ON reservation_3(created_at,id);
CREATE INDEX IF NOT EXISTS idx_res_3_device_recent ON reservation_3(device_id,created_at,id);
