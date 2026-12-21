CREATE TABLE IF NOT EXISTS equipment_tag (
    equipment_id INTEGER NOT NULL,
    tag_id INTEGER NOT NULL,
    PRIMARY KEY (equipment_id,tag_id),
    FOREIGN KEY (equipment_id) REFERENCES equipment(id),
    FOREIGN KEY (tag_id) REFERENCES tag(id)
);
