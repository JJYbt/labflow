SELECT 'reservation_0' AS shard, COUNT(*) AS rows_in_shard FROM reservation_0
UNION ALL SELECT 'reservation_1', COUNT(*) FROM reservation_1
UNION ALL SELECT 'reservation_2', COUNT(*) FROM reservation_2
UNION ALL SELECT 'reservation_3', COUNT(*) FROM reservation_3;

-- 路由一致性校验，四项都应为 0。
SELECT 'reservation_0' AS shard,COUNT(*) AS bad_routes FROM reservation_0 WHERE id % 4<>0 OR device_id % 4<>0
UNION ALL SELECT 'reservation_1',COUNT(*) FROM reservation_1 WHERE id % 4<>1 OR device_id % 4<>1
UNION ALL SELECT 'reservation_2',COUNT(*) FROM reservation_2 WHERE id % 4<>2 OR device_id % 4<>2
UNION ALL SELECT 'reservation_3',COUNT(*) FROM reservation_3 WHERE id % 4<>3 OR device_id % 4<>3;

-- 查询计划：按设备路由后定位单表。
EXPLAIN SELECT * FROM reservation_1 WHERE device_id=1 AND status='COMPLETED' ORDER BY created_at DESC LIMIT 20;
SELECT ROUTINE_NAME, ROUTINE_TYPE FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA=DATABASE();
SHOW TRIGGERS;
