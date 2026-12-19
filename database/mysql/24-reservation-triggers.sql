USE labflow_modular;
SET NAMES utf8mb4;

DELIMITER $$
CREATE TRIGGER IF NOT EXISTS trg_res_0_validate BEFORE INSERT ON reservation_0 FOR EACH ROW
BEGIN
 IF NEW.end_at<=NEW.start_at THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结束时间必须晚于开始时间'; END IF;
 IF MOD(NEW.id,4)<>0 OR MOD(NEW.device_id,4)<>0 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约分表路由不正确'; END IF;
END$$
CREATE TRIGGER IF NOT EXISTS trg_res_0_audit AFTER UPDATE ON reservation_0 FOR EACH ROW
BEGIN
 IF OLD.status<>NEW.status THEN INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(NEW.id,OLD.status,NEW.status,NOW()); END IF;
END$$
CREATE TRIGGER IF NOT EXISTS trg_res_1_validate BEFORE INSERT ON reservation_1 FOR EACH ROW
BEGIN
 IF NEW.end_at<=NEW.start_at THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结束时间必须晚于开始时间'; END IF;
 IF MOD(NEW.id,4)<>1 OR MOD(NEW.device_id,4)<>1 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约分表路由不正确'; END IF;
END$$
CREATE TRIGGER IF NOT EXISTS trg_res_1_audit AFTER UPDATE ON reservation_1 FOR EACH ROW
BEGIN
 IF OLD.status<>NEW.status THEN INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(NEW.id,OLD.status,NEW.status,NOW()); END IF;
END$$
CREATE TRIGGER IF NOT EXISTS trg_res_2_validate BEFORE INSERT ON reservation_2 FOR EACH ROW
BEGIN
 IF NEW.end_at<=NEW.start_at THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结束时间必须晚于开始时间'; END IF;
 IF MOD(NEW.id,4)<>2 OR MOD(NEW.device_id,4)<>2 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约分表路由不正确'; END IF;
END$$
CREATE TRIGGER IF NOT EXISTS trg_res_2_audit AFTER UPDATE ON reservation_2 FOR EACH ROW
BEGIN
 IF OLD.status<>NEW.status THEN INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(NEW.id,OLD.status,NEW.status,NOW()); END IF;
END$$
CREATE TRIGGER IF NOT EXISTS trg_res_3_validate BEFORE INSERT ON reservation_3 FOR EACH ROW
BEGIN
 IF NEW.end_at<=NEW.start_at THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结束时间必须晚于开始时间'; END IF;
 IF MOD(NEW.id,4)<>3 OR MOD(NEW.device_id,4)<>3 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约分表路由不正确'; END IF;
END$$
CREATE TRIGGER IF NOT EXISTS trg_res_3_audit AFTER UPDATE ON reservation_3 FOR EACH ROW
BEGIN
 IF OLD.status<>NEW.status THEN INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(NEW.id,OLD.status,NEW.status,NOW()); END IF;
END$$
DELIMITER ;
