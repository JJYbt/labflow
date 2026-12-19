CREATE VIEW IF NOT EXISTS reservation_all AS
SELECT * FROM reservation_0
UNION ALL
SELECT * FROM reservation_1
UNION ALL
SELECT * FROM reservation_2
UNION ALL
SELECT * FROM reservation_3;
