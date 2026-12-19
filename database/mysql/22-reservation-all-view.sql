USE labflow_modular;

CREATE OR REPLACE VIEW reservation_all AS
SELECT * FROM reservation_0
UNION ALL
SELECT * FROM reservation_1
UNION ALL
SELECT * FROM reservation_2
UNION ALL
SELECT * FROM reservation_3;
