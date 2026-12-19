CREATE TRIGGER IF NOT EXISTS trg_res_1_audit
AFTER UPDATE OF status ON reservation_1
FOR EACH ROW WHEN OLD.status <> NEW.status
BEGIN
    INSERT INTO state_audit(reservation_id, old_status, new_status, created_at)
    VALUES (NEW.id, OLD.status, NEW.status, NEW.updated_at);
END;
