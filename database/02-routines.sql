-- 在数据库初始化时执行；应用运行账号只需要业务 DML 与 EXECUTE 权限。
SET NAMES utf8mb4;
DELIMITER $$
CREATE FUNCTION fn_time_overlaps(a_start DATETIME,a_end DATETIME,b_start DATETIME,b_end DATETIME)
RETURNS TINYINT DETERMINISTIC NO SQL
RETURN a_start < b_end AND a_end > b_start$$
CREATE FUNCTION fn_overdue_minutes(due_at DATETIME,actual_at DATETIME)
RETURNS BIGINT DETERMINISTIC NO SQL
RETURN GREATEST(0,TIMESTAMPDIFF(MINUTE,due_at,actual_at))$$
CREATE TRIGGER trg_res_0_validate BEFORE INSERT ON reservation_0 FOR EACH ROW
BEGIN
 IF NEW.end_at<=NEW.start_at THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结束时间必须晚于开始时间'; END IF;
 IF MOD(NEW.id,4)<>0 OR MOD(NEW.device_id,4)<>0 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约分表路由不正确'; END IF;
END$$
CREATE TRIGGER trg_res_0_audit AFTER UPDATE ON reservation_0 FOR EACH ROW
BEGIN
 IF OLD.status<>NEW.status THEN INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(NEW.id,OLD.status,NEW.status,NOW()); END IF;
END$$
CREATE TRIGGER trg_res_1_validate BEFORE INSERT ON reservation_1 FOR EACH ROW
BEGIN
 IF NEW.end_at<=NEW.start_at THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结束时间必须晚于开始时间'; END IF;
 IF MOD(NEW.id,4)<>1 OR MOD(NEW.device_id,4)<>1 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约分表路由不正确'; END IF;
END$$
CREATE TRIGGER trg_res_1_audit AFTER UPDATE ON reservation_1 FOR EACH ROW
BEGIN
 IF OLD.status<>NEW.status THEN INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(NEW.id,OLD.status,NEW.status,NOW()); END IF;
END$$
CREATE TRIGGER trg_res_2_validate BEFORE INSERT ON reservation_2 FOR EACH ROW
BEGIN
 IF NEW.end_at<=NEW.start_at THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结束时间必须晚于开始时间'; END IF;
 IF MOD(NEW.id,4)<>2 OR MOD(NEW.device_id,4)<>2 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约分表路由不正确'; END IF;
END$$
CREATE TRIGGER trg_res_2_audit AFTER UPDATE ON reservation_2 FOR EACH ROW
BEGIN
 IF OLD.status<>NEW.status THEN INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(NEW.id,OLD.status,NEW.status,NOW()); END IF;
END$$
CREATE TRIGGER trg_res_3_validate BEFORE INSERT ON reservation_3 FOR EACH ROW
BEGIN
 IF NEW.end_at<=NEW.start_at THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结束时间必须晚于开始时间'; END IF;
 IF MOD(NEW.id,4)<>3 OR MOD(NEW.device_id,4)<>3 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约分表路由不正确'; END IF;
END$$
CREATE TRIGGER trg_res_3_audit AFTER UPDATE ON reservation_3 FOR EACH ROW
BEGIN
 IF OLD.status<>NEW.status THEN INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(NEW.id,OLD.status,NEW.status,NOW()); END IF;
END$$
-- 由 Spring 的 @Transactional 事务调用，本过程不自行 COMMIT。
-- 所有设备相关写操作都先锁 equipment 行，固定锁顺序。
CREATE PROCEDURE sp_approve_reservation(IN p_id BIGINT,IN p_actor BIGINT)
BEGIN
 DECLARE v_device BIGINT DEFAULT NULL;
 DECLARE v_lab BIGINT;
 DECLARE v_device_status VARCHAR(20);
 DECLARE v_status VARCHAR(30);
 DECLARE v_start DATETIME;
 DECLARE v_end DATETIME;
 DECLARE v_conflict BIGINT DEFAULT NULL;
 SELECT device_id INTO v_device FROM reservation_all WHERE id=p_id;
 IF v_device IS NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约不存在'; END IF;
 SELECT status,lab_id INTO v_device_status,v_lab FROM equipment WHERE id=v_device FOR UPDATE;
 IF NOT EXISTS(SELECT 1 FROM user_role ur JOIN app_user u ON u.id=ur.user_id WHERE u.id=p_actor AND (ur.role_code='ADMIN' OR (ur.role_code='MANAGER' AND u.managed_lab_id=v_lab))) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='没有该实验室的审批权限';
 END IF;
 CASE MOD(p_id,4)
 WHEN 0 THEN
 SELECT status,start_at,end_at INTO v_status,v_start,v_end FROM reservation_0 WHERE id=p_id FOR UPDATE;
 WHEN 1 THEN
 SELECT status,start_at,end_at INTO v_status,v_start,v_end FROM reservation_1 WHERE id=p_id FOR UPDATE;
 WHEN 2 THEN
 SELECT status,start_at,end_at INTO v_status,v_start,v_end FROM reservation_2 WHERE id=p_id FOR UPDATE;
 WHEN 3 THEN
 SELECT status,start_at,end_at INTO v_status,v_start,v_end FROM reservation_3 WHERE id=p_id FOR UPDATE;
 END CASE;
 IF v_status<>'PENDING' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='此预约已处理，请刷新'; END IF;
 IF v_device_status='MAINTENANCE' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='设备正在维修'; END IF;
 IF v_start<CURRENT_TIMESTAMP THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='预约开始时间已过，请重新申请'; END IF;
 BEGIN
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_conflict=NULL;
  CASE MOD(p_id,4)
   WHEN 0 THEN SELECT id INTO v_conflict FROM reservation_0 WHERE device_id=v_device AND id<>p_id AND status IN ('APPROVED','BORROWED') AND start_at<v_end AND end_at>v_start AND fn_time_overlaps(start_at,end_at,v_start,v_end)=1 LIMIT 1 FOR UPDATE;
   WHEN 1 THEN SELECT id INTO v_conflict FROM reservation_1 WHERE device_id=v_device AND id<>p_id AND status IN ('APPROVED','BORROWED') AND start_at<v_end AND end_at>v_start AND fn_time_overlaps(start_at,end_at,v_start,v_end)=1 LIMIT 1 FOR UPDATE;
   WHEN 2 THEN SELECT id INTO v_conflict FROM reservation_2 WHERE device_id=v_device AND id<>p_id AND status IN ('APPROVED','BORROWED') AND start_at<v_end AND end_at>v_start AND fn_time_overlaps(start_at,end_at,v_start,v_end)=1 LIMIT 1 FOR UPDATE;
   WHEN 3 THEN SELECT id INTO v_conflict FROM reservation_3 WHERE device_id=v_device AND id<>p_id AND status IN ('APPROVED','BORROWED') AND start_at<v_end AND end_at>v_start AND fn_time_overlaps(start_at,end_at,v_start,v_end)=1 LIMIT 1 FOR UPDATE;
  END CASE;
 END;
 IF v_conflict IS NOT NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='该设备在此时间段已有预约'; END IF;
 CASE MOD(p_id,4)
 WHEN 0 THEN UPDATE reservation_0 SET status='APPROVED',updated_at=NOW() WHERE id=p_id;
 WHEN 1 THEN UPDATE reservation_1 SET status='APPROVED',updated_at=NOW() WHERE id=p_id;
 WHEN 2 THEN UPDATE reservation_2 SET status='APPROVED',updated_at=NOW() WHERE id=p_id;
 WHEN 3 THEN UPDATE reservation_3 SET status='APPROVED',updated_at=NOW() WHERE id=p_id;
 END CASE;
 INSERT INTO approval_record(reservation_id,actor_id,decision,note,created_at) VALUES(p_id,p_actor,'APPROVED','审批通过',NOW());
END$$
DELIMITER ;
