USE labflow_modular;

CREATE TABLE IF NOT EXISTS equipment_tag (
    equipment_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    PRIMARY KEY (equipment_id,tag_id),
    FOREIGN KEY (equipment_id) REFERENCES equipment(id),
    FOREIGN KEY (tag_id) REFERENCES tag(id)
) ENGINE=InnoDB;
